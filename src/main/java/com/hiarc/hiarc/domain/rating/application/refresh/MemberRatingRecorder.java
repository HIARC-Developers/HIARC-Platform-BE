package com.hiarc.hiarc.domain.rating.application.refresh;

import com.hiarc.hiarc.domain.common.status.ActiveStatus;
import com.hiarc.hiarc.domain.common.status.ApplicationStatus;
import com.hiarc.hiarc.domain.member.dao.MemberV3Repository;
import com.hiarc.hiarc.domain.member.domain.MemberV3;
import com.hiarc.hiarc.domain.rating.application.RatingQueryService;
import com.hiarc.hiarc.domain.rating.dao.EventScoreV3Repository;
import com.hiarc.hiarc.domain.rating.dao.RatingV3Repository;
import com.hiarc.hiarc.domain.rating.dao.SeasonScoreV3Repository;
import com.hiarc.hiarc.domain.rating.dao.SolvedProblemV3Repository;
import com.hiarc.hiarc.domain.rating.domain.Event;
import com.hiarc.hiarc.domain.rating.domain.EventScoreV3;
import com.hiarc.hiarc.domain.rating.domain.RatingV3;
import com.hiarc.hiarc.domain.rating.domain.Season;
import com.hiarc.hiarc.domain.rating.domain.SeasonScoreV3;
import com.hiarc.hiarc.domain.rating.domain.SolvedActivity;
import com.hiarc.hiarc.domain.rating.domain.SolvedProblemV3;
import com.hiarc.hiarc.domain.rating.domain.Tier;
import com.hiarc.hiarc.domain.rating.domain.event.MemberHandleExpiredEvent;
import com.hiarc.hiarc.domain.rating.domain.service.RatingTierPolicy;
import com.hiarc.hiarc.domain.rating.domain.service.SolvedProblemScoringPolicy;
import com.hiarc.hiarc.domain.semester.dao.SemesterMemberV3Repository;
import com.hiarc.hiarc.domain.semester.dao.SemesterRepository;
import com.hiarc.hiarc.domain.semester.domain.Semester;
import com.hiarc.hiarc.domain.semester.domain.SemesterMemberV3;
import com.hiarc.hiarc.global.solvedac.SolvedAcUser;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.Optional;
import lombok.RequiredArgsConstructor;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

/**
 * {@link MemberRatingRefresher} 의 트랜잭션 부분. 읽기, 도메인 호출, 저장만 하고 solved.ac 는 부르지 않는다.
 *
 * <p>쓰는 메서드는 모두 레이팅 행을 {@code SELECT ... FOR UPDATE} 로 잡고 시작한다. 06:00 일일 초기화의 벌크 UPDATE 와 겹쳐도 한쪽이 다른 쪽의 결과를
 * 덮어쓰지 않는다.
 */
@Component
@RequiredArgsConstructor
public class MemberRatingRecorder {

    private final MemberV3Repository memberV3Repository;
    private final SemesterRepository semesterRepository;
    private final SemesterMemberV3Repository semesterMemberV3Repository;
    private final RatingV3Repository ratingV3Repository;
    private final SeasonScoreV3Repository seasonScoreV3Repository;
    private final EventScoreV3Repository eventScoreV3Repository;
    private final SolvedProblemV3Repository solvedProblemV3Repository;
    private final RatingQueryService ratingQueryService;
    private final RatingTierPolicy ratingTierPolicy;
    private final SolvedProblemScoringPolicy solvedProblemScoringPolicy;
    private final ApplicationEventPublisher eventPublisher;

    /**
     * 갱신 대상인지 보고 시작에 필요한 값을 읽는다. 큐에 들어간 뒤 사정이 바뀌었을 수 있어 다시 본다.
     *
     * @return 회원이 없거나, 핸들을 다시 확인해야 하거나, 현재 학기 승인 학회원이 아니면 빈 값
     */
    @Transactional(readOnly = true)
    public Optional<RefreshTarget> loadTarget(long memberV3Id) {
        MemberV3 member = memberV3Repository.findById(memberV3Id).orElse(null);
        if (member == null || member.needsHandleRecheck()) {
            return Optional.empty();
        }
        Semester semester = semesterRepository
                .findBySemesterStatus(ActiveStatus.IN_PROGRESS)
                .orElse(null);
        if (semester == null) {
            return Optional.empty();
        }
        return semesterMemberV3Repository
                .findBySemesterAndMember(semester, member)
                .filter(semesterMember -> semesterMember.getApplicationStatus() == ApplicationStatus.APPROVED)
                .map(semesterMember -> new RefreshTarget(
                        memberV3Id,
                        member.getHandle(),
                        semester.getId(),
                        semesterMember.getId(),
                        semester.getStartDate(),
                        ratingV3Repository
                                .findByMemberId(memberV3Id)
                                .map(RatingV3::getFeedCursorEventId)
                                .orElse(null)));
    }

    /**
     * 푼 문제 수가 지난번과 같으면 티어와 갱신 시각만 반영한다.
     *
     * @return 같아서 반영했으면 {@code true}. 다르거나 처음 갱신하는 회원이면 아무것도 쓰지 않고 {@code false}
     */
    @Transactional
    public boolean recordIfSolvedCountUnchanged(RefreshTarget target, SolvedAcUser user, OffsetDateTime now) {
        RatingV3 rating =
                ratingV3Repository.findForUpdateByMemberId(target.memberV3Id()).orElse(null);
        if (rating == null || !rating.isSolvedCountUnchanged(user.solvedCount())) {
            return false;
        }
        SeasonScoreV3 seasonScore = currentSeasonScore(target).orElse(null);
        ratingTierPolicy.apply(rating, seasonScore, Tier.getTier(user.tier()));
        rating.markRefreshed(now);
        return true;
    }

    /**
     * 피드에서 새로 읽은 풀이를 반영한다. 티어를 먼저 반영한다. 일일 스트릭 임계가 티어를 따르기 때문이다.
     *
     * <p>원장에 이미 있는 문제는 반영 전에 한 번의 조회로 거른다. 같은 트랜잭션에서 유니크 위반을 잡고 넘어가면 트랜잭션이 rollback-only 가 되어 이 회원의
     * 반영이 통째로 사라지기 때문이다. {@code solved_problem_v3} 의 유니크 제약은 마지막 방어선이다.
     */
    @Transactional
    public void recordFeed(
            RefreshTarget target, SolvedAcUser user, SolvedActivityFeedReader.FeedRead feed, OffsetDateTime now) {
        RatingV3 rating = lockOrCreateRating(target.memberV3Id());
        SeasonScoreV3 seasonScore = currentSeasonScore(target).orElse(null);
        EventScoreV3 eventScore = seasonScore == null
                ? null
                : currentEventScore(target, seasonScore).orElse(null);

        ratingTierPolicy.apply(rating, seasonScore, Tier.getTier(user.tier()));

        List<Integer> problemIds = feed.activities().stream()
                .map(SolvedActivity::problemId)
                .distinct()
                .toList();
        List<SolvedProblemV3> ledger = problemIds.isEmpty()
                ? List.of()
                : solvedProblemV3Repository.findAllByMemberIdAndProblemIdIn(target.memberV3Id(), problemIds);
        SolvedProblemScoringPolicy.Result result =
                solvedProblemScoringPolicy.apply(rating, seasonScore, eventScore, feed.activities(), ledger);
        solvedProblemV3Repository.saveAll(result.recorded());

        if (feed.newestEventId() != null) {
            rating.moveFeedCursor(feed.newestEventId(), feed.newestOccurredAt());
        }
        rating.observeSolvedCount(user.solvedCount());
        rating.markRefreshed(now);
    }

    /**
     * solved.ac 가 핸들을 모른다고 답했다. 갱신 시각을 남기고 회원 쪽에 알린다. 회원 행은 건드리지 않는다.
     *
     * <p>이벤트는 이 트랜잭션 안에서 발행해야 레지스트리에 남는다. 레이팅이 아직 없는 회원이면 레이팅을 만들지 않는다.
     */
    @Transactional
    public void recordHandleExpired(RefreshTarget target, OffsetDateTime now) {
        ratingV3Repository.findForUpdateByMemberId(target.memberV3Id()).ifPresent(rating -> rating.markRefreshed(now));
        eventPublisher.publishEvent(new MemberHandleExpiredEvent(target.memberV3Id(), target.handle()));
    }

    private RatingV3 lockOrCreateRating(long memberV3Id) {
        return ratingV3Repository
                .findForUpdateByMemberId(memberV3Id)
                .orElseGet(() ->
                        ratingV3Repository.save(RatingV3.createFor(memberV3Repository.getReferenceById(memberV3Id))));
    }

    /**
     * 진행 중인 시즌의 이 학회원 점수. 시즌을 연 뒤 승인된 학회원이면 여기서 만든다. 시즌이 현재 학기 것이 아니면 비어 있다.
     */
    private Optional<SeasonScoreV3> currentSeasonScore(RefreshTarget target) {
        Optional<Season> season = ratingQueryService
                .getCurrentSeason()
                .filter(s -> s.getSemester() != null && s.getSemester().getId() == target.semesterId());
        if (season.isEmpty()) {
            return Optional.empty();
        }
        SemesterMemberV3 semesterMember = semesterMemberV3Repository.getReferenceById(target.semesterMemberV3Id());
        return Optional.of(seasonScoreV3Repository
                .findBySeasonAndSemesterMember(season.get(), semesterMember)
                .orElseGet(() -> seasonScoreV3Repository.save(SeasonScoreV3.createFor(season.get(), semesterMember))));
    }

    /** 진행 중인 이벤트의 이 학회원 점수. 이벤트를 연 뒤 승인된 학회원이면 여기서 만든다. 이벤트가 이 시즌 것이 아니면 비어 있다. */
    private Optional<EventScoreV3> currentEventScore(RefreshTarget target, SeasonScoreV3 seasonScore) {
        Optional<Event> event = ratingQueryService
                .getCurrentEvent()
                .filter(e -> e.getSeason() != null
                        && e.getSeason().getId().equals(seasonScore.getSeason().getId()));
        if (event.isEmpty()) {
            return Optional.empty();
        }
        SemesterMemberV3 semesterMember = semesterMemberV3Repository.getReferenceById(target.semesterMemberV3Id());
        return Optional.of(eventScoreV3Repository
                .findByEventAndSemesterMember(event.get(), semesterMember)
                .orElseGet(() -> eventScoreV3Repository.save(EventScoreV3.createFor(event.get(), semesterMember))));
    }
}
