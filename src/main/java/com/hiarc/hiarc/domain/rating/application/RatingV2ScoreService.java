package com.hiarc.hiarc.domain.rating.application;

import com.hiarc.hiarc.domain.rating.application.support.SolvedStatsScorer;
import com.hiarc.hiarc.domain.rating.dao.EventScoreV2Repository;
import com.hiarc.hiarc.domain.rating.dao.RatingV2Repository;
import com.hiarc.hiarc.domain.rating.dao.SeasonScoreV2Repository;
import com.hiarc.hiarc.domain.rating.domain.Event;
import com.hiarc.hiarc.domain.rating.domain.EventScoreV2;
import com.hiarc.hiarc.domain.rating.domain.RatingV2;
import com.hiarc.hiarc.domain.rating.domain.Season;
import com.hiarc.hiarc.domain.rating.domain.SeasonScoreV2;
import com.hiarc.hiarc.domain.rating.domain.Tier;
import com.hiarc.hiarc.domain.semester.domain.LegacySemesterMember;
import com.hiarc.hiarc.global.common.apiPayload.code.status.ErrorStatus;
import com.hiarc.hiarc.global.common.exception.GeneralException;
import com.hiarc.hiarc.global.linearsolve.dto.UserSolvedStats;
import java.time.OffsetDateTime;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * 레이팅 v2 쓰기 경로 — LinearSolve 기간 증분을 점수에 반영한다.
 *
 * <p>구 {@code RatingScoreService} 와 두 가지가 다르다.
 *
 * <ol>
 *   <li><b>입력이 증분이다.</b> 구 코드는 누적 스냅샷 두 장의 diff 를 계산했다. 여기서는 받은 값이 곧 그 기간의 증분이다.
 *   <li><b>초기화 래치가 없다.</b> 구 코드의 {@code isSolvedUpdatable}/{@code isTierUpdatable} 은 커서
 *       ({@link RatingV2#getStatsCursorAt()})가 대체한다.
 * </ol>
 *
 * <p><b>외부 호출은 이 서비스 밖에서 한다.</b> 여기 있는 메서드는 트랜잭션 경계이므로 안에서 LinearSolve 를 호출하면 네트워크 지연만큼 커넥션을 붙잡게
 * 된다. 배치({@code RatingBatchScheduler})가 호출을 마친 뒤 결과만 넘긴다.
 */
@Service
@RequiredArgsConstructor
public class RatingV2ScoreService {

    private final RatingV2Repository ratingV2Repository;
    private final SeasonScoreV2Repository seasonScoreV2Repository;
    private final EventScoreV2Repository eventScoreV2Repository;
    private final RatingQueryService ratingQueryService;

    /**
     * 한 구간의 풀이 집계를 점수에 반영하고 커서를 전진시킨다.
     *
     * <p><b>점수가 0 이어도 커서는 전진한다.</b> "그 기간에 푼 문제가 없다" 는 정상적인 결과이고, 전진시키지 않으면 그 회원은 같은 구간을 영원히 다시
     * 조회한다. 반대로 <b>호출이 실패한 구간은 이 메서드에 도달하지 않으므로</b> 커서가 그대로 남아 다음 틱에 재시도된다(§3.3).
     *
     * <p>점수가 0 이면 시즌·이벤트 점수 행을 <b>만들지 않는다</b>. 15분마다 전 회원의 빈 행을 만들 이유가 없다.
     *
     * @param semesterMember 반영 대상. 점수 v2 가 이 참조를 갖는다.
     * @param stats 해당 구간의 풀이 집계. {@code null} 이면 점수 0 으로 다룬다 — 응답의 {@code users} 맵에 없는 회원이다.
     * @param windowEnd 반영한 구간의 {@code to}. 커서가 여기까지 전진한다.
     */
    @Transactional
    public void applySolvedStats(LegacySemesterMember semesterMember, UserSolvedStats stats, OffsetDateTime windowEnd) {
        RatingV2 rating = findRating(semesterMember);

        int scoreDiff = SolvedStatsScorer.score(stats);
        if (scoreDiff > 0) {
            scoreDiff = applyEventMultiplierAndScore(semesterMember, scoreDiff);
            applySeasonScore(semesterMember, scoreDiff);
            rating.increaseScore(scoreDiff);
        }

        rating.advanceCursorTo(windowEnd);
    }

    /**
     * 티어를 갱신하고, 시즌 중이면 디비전을 시즌 스냅샷에 동결한다.
     *
     * <p>구 코드는 생애 1회 래치로 "첫 관측" 을 판정했다. 래치가 커서로 대체되면서 남은 유일한 용도가 이 디비전 스냅샷 시점인데, v2 는
     * <b>{@code SeasonScoreV2.division} 이 아직 비어 있는가</b> 로 판정한다 ({@link SeasonScoreV2#updateDivision} 이
     * 확정 후 호출을 무시한다).
     *
     * <p>"행이 아직 없는가" 가 아니라 "디비전이 아직 비었는가" 인 이유: 관리자 일괄 생성(시즌 개설 시)이 티어 관측보다 먼저 일어날 수 있다. 행 존재로
     * 판정하면 그렇게 미리 만들어진 행은 디비전이 영원히 {@code null} 로 남아 <b>디비전 랭킹에서 통째로 빠진다</b>. 구 코드도 일괄 생성 직후 첫
     * 관측이 디비전을 채웠다 — 같은 결과다.
     *
     * <p>스냅샷 확정은 <b>이 경로에서만</b> 한다 — 여기의 {@code tier} 는 방금 관측한 값이라 믿을 수 있다. 점수 반영 경로의
     * {@code rating.getTier()} 는 티어 갱신이 실패한 틱에는 낡은 값이라, 거기서 확정하면 잘못된 디비전이 영구히 굳는다.
     *
     * <p>시즌 중에는 {@code RatingV2.division} 도 스냅샷 값으로 동결한다 — 티어는 언제든 바뀌지만 디비전은 시즌 동안 바뀌면 안 된다.
     * 시즌이 끝나면 다음 틱부터 티어 기준으로 따라잡는다.
     */
    @Transactional
    public void updateTier(LegacySemesterMember semesterMember, Tier tier) {
        RatingV2 rating = findRating(semesterMember);
        Season currentSeason = ratingQueryService.getCurrentSeason().orElse(null);

        if (currentSeason == null) {
            rating.updateTierAndDivision(tier);
            return;
        }

        SeasonScoreV2 seasonScore = seasonScore(currentSeason, semesterMember);
        seasonScore.updateDivision(tier);
        rating.updateTierWithFrozenDivision(tier, seasonScore.getDivision());
    }

    private RatingV2 findRating(LegacySemesterMember semesterMember) {
        return ratingV2Repository
                .findByMember(semesterMember.getMember())
                .orElseThrow(() -> new GeneralException(ErrorStatus.RATING_NOT_FOUND));
    }

    /**
     * 이벤트가 진행 중이면 배율을 곱하고 이벤트 점수에 반영한다.
     *
     * <p>배율이 적용된 값이 <b>시즌 점수와 총점에도 그대로 쓰인다</b> — 구 {@code RatingScoreService:69} 와 같은 동작이다.
     */
    private int applyEventMultiplierAndScore(LegacySemesterMember semesterMember, int scoreDiff) {
        Event currentEvent = ratingQueryService.getCurrentEvent().orElse(null);
        if (currentEvent == null) {
            return scoreDiff;
        }

        int multiplied = scoreDiff * currentEvent.getScoreMultiplier();
        EventScoreV2 eventScore = eventScoreV2Repository
                .findByEventAndSemesterMember(currentEvent, semesterMember)
                .orElseGet(() -> eventScoreV2Repository.save(EventScoreV2.createFor(currentEvent, semesterMember)));
        eventScore.increaseScore(multiplied);
        return multiplied;
    }

    private void applySeasonScore(LegacySemesterMember semesterMember, int scoreDiff) {
        ratingQueryService.getCurrentSeason().ifPresent(season -> seasonScore(season, semesterMember)
                .increaseScore(scoreDiff));
    }

    /**
     * 시즌 점수 행을 얻는다(없으면 만든다). 디비전 확정은 여기서 하지 않는다 — {@link #updateTier} 만 방금 관측한 티어로 확정한다.
     * 대신 확정 전({@code null}) 구간은 다음 성공 티어 틱까지 디비전 랭킹에서 잠시 빠지는 것을 감수한다.
     */
    private SeasonScoreV2 seasonScore(Season season, LegacySemesterMember semesterMember) {
        return seasonScoreV2Repository
                .findBySeasonAndSemesterMember(season, semesterMember)
                .orElseGet(() -> seasonScoreV2Repository.save(SeasonScoreV2.createFor(season, semesterMember)));
    }
}
