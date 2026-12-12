package com.hiarc.hiarc.domain.rating.application.refresh;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import com.hiarc.hiarc.domain.common.status.ApplicationStatus;
import com.hiarc.hiarc.domain.member.dao.MemberV3Repository;
import com.hiarc.hiarc.domain.member.domain.MemberV3;
import com.hiarc.hiarc.domain.rating.application.refresh.RefreshResult.Outcome;
import com.hiarc.hiarc.domain.rating.dao.EventRepository;
import com.hiarc.hiarc.domain.rating.dao.EventScoreV3Repository;
import com.hiarc.hiarc.domain.rating.dao.RatingV3Repository;
import com.hiarc.hiarc.domain.rating.dao.SeasonRepository;
import com.hiarc.hiarc.domain.rating.dao.SeasonScoreV3Repository;
import com.hiarc.hiarc.domain.rating.dao.SolvedProblemV3Repository;
import com.hiarc.hiarc.domain.rating.domain.Division;
import com.hiarc.hiarc.domain.rating.domain.Event;
import com.hiarc.hiarc.domain.rating.domain.RatingV3;
import com.hiarc.hiarc.domain.rating.domain.Season;
import com.hiarc.hiarc.domain.rating.domain.SolvedProblemV3;
import com.hiarc.hiarc.domain.rating.domain.Tier;
import com.hiarc.hiarc.domain.rating.domain.event.MemberHandleExpiredEvent;
import com.hiarc.hiarc.domain.semester.dao.SemesterMemberV3Repository;
import com.hiarc.hiarc.domain.semester.dao.SemesterRepository;
import com.hiarc.hiarc.domain.semester.domain.Semester;
import com.hiarc.hiarc.domain.semester.domain.SemesterMemberV3;
import com.hiarc.hiarc.domain.semester.domain.SemesterType;
import com.hiarc.hiarc.global.solvedac.SolvedAcCallPurpose;
import com.hiarc.hiarc.global.solvedac.SolvedAcFeedEvent;
import com.hiarc.hiarc.global.solvedac.SolvedAcFeedEvent.Type;
import com.hiarc.hiarc.global.solvedac.SolvedAcFeedPage;
import com.hiarc.hiarc.global.solvedac.SolvedAcProblem;
import com.hiarc.hiarc.global.solvedac.SolvedAcUser;
import com.hiarc.hiarc.global.solvedac.exception.SolvedAcAuthException;
import com.hiarc.hiarc.global.solvedac.exception.SolvedAcRateLimitedException;
import com.hiarc.hiarc.global.solvedac.exception.SolvedAcUnavailableException;
import com.hiarc.hiarc.global.solvedac.exception.SolvedAcUserNotFoundException;
import com.hiarc.hiarc.support.IntegrationTestSupport;
import com.hiarc.hiarc.support.fixture.MemberFixture;
import com.hiarc.hiarc.support.fixture.SemesterFixture;
import jakarta.persistence.EntityManager;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.OffsetDateTime;
import java.time.ZoneId;
import java.util.Comparator;
import java.util.List;
import org.assertj.core.groups.Tuple;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.test.context.event.ApplicationEvents;
import org.springframework.test.context.event.RecordApplicationEvents;

/**
 * {@link MemberRatingRefresher} 통합 테스트. solved.ac 파사드만 대체하고 저장은 실제 H2 에 한다.
 *
 * <p>학기는 1년 전 1학기로 둔다. 학기 시작이 7일 안이면 반영 하한이 학기 시작으로 바뀌어, 학기 초에 돌릴 때만 결과가 달라지기 때문이다. 갱신기는 학기
 * 상태(진행 중)로 현재 학기를 고르므로 날짜와 무관하게 현재 학기다.
 */
@RecordApplicationEvents
class MemberRatingRefresherTest extends IntegrationTestSupport {

    private static final String HANDLE = "alpha_handle";

    @Autowired
    private MemberRatingRefresher refresher;

    @Autowired
    private SemesterRepository semesterRepository;

    @Autowired
    private SemesterMemberV3Repository semesterMemberV3Repository;

    @Autowired
    private MemberV3Repository memberV3Repository;

    @Autowired
    private RatingV3Repository ratingV3Repository;

    @Autowired
    private SeasonRepository seasonRepository;

    @Autowired
    private EventRepository eventRepository;

    @Autowired
    private SeasonScoreV3Repository seasonScoreV3Repository;

    @Autowired
    private EventScoreV3Repository eventScoreV3Repository;

    @Autowired
    private SolvedProblemV3Repository solvedProblemV3Repository;

    @Autowired
    private EntityManager em;

    @Autowired
    private ApplicationEvents events;

    private Semester semester;
    private MemberV3 member;
    private SemesterMemberV3 semesterMember;
    private Instant now;

    @BeforeEach
    void setUp() {
        semester = semesterRepository.save(
                SemesterFixture.inProgress(null, LocalDate.now().getYear() - 1, SemesterType.FIRST));
        member = memberV3Repository.save(MemberFixture.regularNamed("alpha"));
        semesterMember =
                semesterMemberV3Repository.save(SemesterMemberV3.createApprovedSemesterMember(semester, member));
        now = Instant.now();
    }

    private static SolvedAcFeedEvent solved(long id, Instant at, int problemId, int level) {
        return new SolvedAcFeedEvent(
                id,
                Type.SOLVED,
                at,
                new SolvedAcProblem(
                        problemId,
                        "",
                        level,
                        false,
                        List.of(new SolvedAcProblem.JudgeId("boj", String.valueOf(problemId), ""))));
    }

    private static SolvedAcFeedEvent unsolved(long id, Instant at, int problemId) {
        return new SolvedAcFeedEvent(id, Type.UNSOLVED, at, new SolvedAcProblem(problemId, "", 6, false, List.of()));
    }

    private void user(int tier, int solvedCount) {
        when(solvedAcFacade.fetchUser(HANDLE, SolvedAcCallPurpose.BATCH))
                .thenReturn(new SolvedAcUser(1L, HANDLE, tier, solvedCount));
    }

    private void feed(SolvedAcFeedEvent... newestFirst) {
        when(solvedAcFacade.fetchActivityFeed(eq(HANDLE), isNull(), eq(100), eq(SolvedAcCallPurpose.BATCH)))
                .thenReturn(new SolvedAcFeedPage(List.of(newestFirst), null));
    }

    private RatingV3 rating() {
        em.flush();
        em.clear();
        return ratingV3Repository.findByMemberId(member.getId()).orElseThrow();
    }

    private List<SolvedProblemV3> ledgerOldestFirst() {
        return solvedProblemV3Repository.findAll().stream()
                .filter(row -> row.getMember().getId().equals(member.getId()))
                .sorted(Comparator.comparing(SolvedProblemV3::getSolvedAt))
                .toList();
    }

    private Season openSeason() {
        return seasonRepository.save(Season.createSeason(
                "시즌", LocalDateTime.now().minusDays(1), LocalDateTime.now().plusDays(1), semester));
    }

    @Nested
    @DisplayName("피드 반영")
    class Feed {

        @Test
        @DisplayName("처음 갱신하는 회원은 반영 하한까지 피드를 읽어 원장·점수·커서·푼 문제 수를 한 번에 남긴다")
        void firstRefresh() {
            user(Tier.GOLD_5.getLevel(), 100);
            feed(
                    solved(3, now.minus(Duration.ofHours(1)), 1000, Tier.GOLD_5.getLevel()),
                    solved(2, now.minus(Duration.ofHours(2)), 1001, Tier.SILVER_5.getLevel()),
                    solved(1, now.minus(Duration.ofDays(8)), 1002, Tier.GOLD_1.getLevel()));

            RefreshResult result = refresher.refresh(member.getId());

            assertThat(result).isEqualTo(RefreshResult.of(Outcome.UPDATED, 1, 2));
            RatingV3 rating = rating();
            assertThat(rating.getTier()).isEqualTo(Tier.GOLD_5);
            assertThat(rating.getDivision()).isEqualTo(Division.DIV_2);
            assertThat(rating.getTotalScore()).as("하한보다 오래된 풀이는 반영하지 않는다").isEqualTo(12 + 6);
            assertThat(rating.getDailyScore()).isEqualTo(18);
            assertThat(rating.getFeedCursorEventId()).isEqualTo(3L);
            assertThat(rating.getLastSolvedCount()).isEqualTo(100);
            assertThat(rating.getLastRefreshedAt()).isNotNull();
            assertThat(ledgerOldestFirst())
                    .extracting(SolvedProblemV3::getProblemId, SolvedProblemV3::getPoints)
                    .containsExactly(Tuple.tuple(1001, 6), Tuple.tuple(1000, 12));
        }

        @Test
        @DisplayName("다음 갱신은 피드 커서에서 멈추고, 원장에 있는 문제를 다시 풀어도 점수를 더하지 않는다")
        void doesNotApplyTwice() {
            user(Tier.GOLD_5.getLevel(), 100);
            feed(
                    solved(3, now.minus(Duration.ofHours(3)), 1000, Tier.GOLD_5.getLevel()),
                    solved(2, now.minus(Duration.ofHours(4)), 1001, Tier.SILVER_5.getLevel()));
            refresher.refresh(member.getId());
            em.flush();
            em.clear();

            user(Tier.GOLD_5.getLevel(), 102);
            feed(
                    solved(6, now.minus(Duration.ofMinutes(10)), 1000, Tier.GOLD_5.getLevel()),
                    unsolved(5, now.minus(Duration.ofMinutes(20)), 1000),
                    solved(4, now.minus(Duration.ofMinutes(30)), 1003, Tier.BRONZE_1.getLevel()),
                    solved(3, now.minus(Duration.ofHours(3)), 1000, Tier.GOLD_5.getLevel()),
                    solved(2, now.minus(Duration.ofHours(4)), 1001, Tier.SILVER_5.getLevel()));

            RefreshResult result = refresher.refresh(member.getId());

            assertThat(result.outcome()).isEqualTo(Outcome.UPDATED);
            RatingV3 rating = rating();
            assertThat(rating.getTotalScore()).isEqualTo(12 + 6 + 5);
            assertThat(rating.getFeedCursorEventId()).isEqualTo(6L);
            assertThat(rating.getLastSolvedCount()).isEqualTo(102);
            assertThat(ledgerOldestFirst()).hasSize(3).allSatisfy(row -> assertThat(row.getUnsolvedAt())
                    .isNull());
        }

        @Test
        @DisplayName("진행 중인 시즌·이벤트가 있으면 점수 행을 만들고 이벤트 배율을 곱해 함께 더한다")
        void seasonAndEvent() {
            Season season = openSeason();
            Event event = eventRepository.save(Event.createEvent(
                    "이벤트",
                    2,
                    LocalDateTime.now().minusHours(1),
                    LocalDateTime.now().plusHours(1),
                    season));
            user(Tier.PLATINUM_5.getLevel(), 100);
            feed(solved(1, now.minus(Duration.ofMinutes(5)), 1000, Tier.GOLD_5.getLevel()));

            refresher.refresh(member.getId());

            RatingV3 rating = rating();
            assertThat(rating.getTotalScore()).isEqualTo(24);
            assertThat(rating.getDivision()).as("시즌 중 디비전은 시즌 점수의 스냅샷을 따른다").isEqualTo(Division.DIV_1);
            assertThat(seasonScoreV3Repository.findBySeasonAndSemesterMember(season, semesterMember))
                    .get()
                    .satisfies(score -> {
                        assertThat(score.getScore()).isEqualTo(24);
                        assertThat(score.getDivision()).isEqualTo(Division.DIV_1);
                    });
            assertThat(eventScoreV3Repository.findByEventAndSemesterMember(event, semesterMember))
                    .get()
                    .extracting(score -> score.getScore())
                    .isEqualTo(24);
        }
    }

    @Nested
    @DisplayName("푼 문제 수가 그대로면")
    class Unchanged {

        @Test
        @DisplayName("피드를 읽지 않고 티어와 갱신 시각만 반영한다")
        void skipsFeed() {
            RatingV3 existing = RatingV3.createFor(member);
            existing.observeSolvedCount(100);
            ratingV3Repository.save(existing);
            user(Tier.GOLD_1.getLevel(), 100);

            RefreshResult result = refresher.refresh(member.getId());

            assertThat(result).isEqualTo(RefreshResult.of(Outcome.UNCHANGED, 0, 1));
            verify(solvedAcFacade, never()).fetchActivityFeed(anyString(), any(), anyInt(), any());
            RatingV3 rating = rating();
            assertThat(rating.getTier()).isEqualTo(Tier.GOLD_1);
            assertThat(rating.getLastRefreshedAt()).isNotNull();
        }

        @Test
        @DisplayName("시즌 중이면 시즌 점수 행을 만들어 디비전을 고정한다")
        void freezesDivisionInSeason() {
            Season season = openSeason();
            RatingV3 existing = RatingV3.createFor(member);
            existing.observeSolvedCount(100);
            ratingV3Repository.save(existing);
            user(Tier.SILVER_1.getLevel(), 100);
            refresher.refresh(member.getId());

            user(Tier.PLATINUM_5.getLevel(), 100);
            refresher.refresh(member.getId());

            RatingV3 rating = rating();
            assertThat(rating.getTier()).isEqualTo(Tier.PLATINUM_5);
            assertThat(rating.getDivision()).isEqualTo(Division.DIV_3);
            assertThat(seasonScoreV3Repository.findBySeasonAndSemesterMember(season, semesterMember))
                    .get()
                    .extracting(score -> score.getDivision())
                    .isEqualTo(Division.DIV_3);
        }
    }

    @Nested
    @DisplayName("solved.ac 가 실패하면")
    class Failures {

        @Test
        @DisplayName("핸들 404 면 회원 쪽에 알리고 레이팅을 새로 만들지 않는다")
        void handleNotFound() {
            when(solvedAcFacade.fetchUser(HANDLE, SolvedAcCallPurpose.BATCH))
                    .thenThrow(new SolvedAcUserNotFoundException());

            RefreshResult result = refresher.refresh(member.getId());

            assertThat(result.outcome()).isEqualTo(Outcome.HANDLE_EXPIRED);
            assertThat(events.stream(MemberHandleExpiredEvent.class))
                    .containsExactly(new MemberHandleExpiredEvent(member.getId(), HANDLE));
            assertThat(ratingV3Repository.findByMemberId(member.getId())).isEmpty();
        }

        @Test
        @DisplayName("핸들 404 면 있던 레이팅의 갱신 시각만 남긴다")
        void handleNotFoundKeepsRating() {
            RatingV3 existing = RatingV3.createFor(member);
            existing.increaseScore(30);
            ratingV3Repository.save(existing);
            when(solvedAcFacade.fetchUser(HANDLE, SolvedAcCallPurpose.BATCH))
                    .thenThrow(new SolvedAcUserNotFoundException());

            refresher.refresh(member.getId());

            RatingV3 rating = rating();
            assertThat(rating.getTotalScore()).isEqualTo(30);
            assertThat(rating.getLastRefreshedAt()).isNotNull();
        }

        @Test
        @DisplayName("피드를 읽다 요청 한도에 걸리면 아무것도 쓰지 않는다")
        void rateLimitedMidFeed() {
            user(Tier.GOLD_5.getLevel(), 100);
            when(solvedAcFacade.fetchActivityFeed(eq(HANDLE), isNull(), eq(100), eq(SolvedAcCallPurpose.BATCH)))
                    .thenThrow(new SolvedAcRateLimitedException(Duration.ofSeconds(1)));

            RefreshResult result = refresher.refresh(member.getId());

            assertThat(result).isEqualTo(RefreshResult.of(Outcome.RATE_LIMITED, 0, 1));
            assertThat(ratingV3Repository.findByMemberId(member.getId())).isEmpty();
        }

        @Test
        @DisplayName("장애면 FAILED 로 알리고 아무것도 쓰지 않는다")
        void unavailable() {
            when(solvedAcFacade.fetchUser(HANDLE, SolvedAcCallPurpose.BATCH))
                    .thenThrow(new SolvedAcUnavailableException());

            RefreshResult result = refresher.refresh(member.getId());

            assertThat(result.outcome()).isEqualTo(Outcome.FAILED);
            assertThat(ratingV3Repository.findByMemberId(member.getId())).isEmpty();
        }

        @Test
        @DisplayName("자격 증명이 거부되면 AUTH_FAILED 로 알려 워커가 이번 주기를 멈추게 한다")
        void authFailed() {
            when(solvedAcFacade.fetchUser(HANDLE, SolvedAcCallPurpose.BATCH)).thenThrow(new SolvedAcAuthException());

            RefreshResult result = refresher.refresh(member.getId());

            assertThat(result.outcome()).isEqualTo(Outcome.AUTH_FAILED);
            assertThat(ratingV3Repository.findByMemberId(member.getId())).isEmpty();
        }
    }

    @Nested
    @DisplayName("갱신 대상이 아니면 solved.ac 를 부르지 않는다")
    class Skips {

        @Test
        @DisplayName("현재 학기에 승인되지 않은 학회원")
        void notApproved() {
            semesterMember.updateApplicationStatusOnly(ApplicationStatus.PENDING_APPROVAL);

            assertThat(refresher.refresh(member.getId()).outcome()).isEqualTo(Outcome.SKIPPED);
            verifyNoInteractions(solvedAcFacade);
        }

        @Test
        @DisplayName("핸들을 다시 확인해야 하는 회원")
        void staleHandle() {
            member.markHandleStale(OffsetDateTime.now());

            assertThat(refresher.refresh(member.getId()).outcome()).isEqualTo(Outcome.SKIPPED);
            verifyNoInteractions(solvedAcFacade);
        }

        @Test
        @DisplayName("없는 회원")
        void missingMember() {
            assertThat(refresher.refresh(-1L).outcome()).isEqualTo(Outcome.SKIPPED);
            verifyNoInteractions(solvedAcFacade);
        }
    }

    @Nested
    @DisplayName("반영 하한")
    class Floor {

        @Test
        @DisplayName("학기가 7일 전보다 먼저 시작했으면 지금 - 7일이다")
        void backfillLimit() {
            OffsetDateTime at = OffsetDateTime.of(
                    2026, 12, 12, 12, 0, 0, 0, OffsetDateTime.now().getOffset());
            RefreshTarget target = new RefreshTarget(1L, HANDLE, 1L, 1L, LocalDate.of(2026, 9, 1), null);

            assertThat(refresher.floorOf(target, at)).isEqualTo(at.minusDays(7).toInstant());
        }

        @Test
        @DisplayName("학기가 7일 안에 시작했으면 학기 시작이다")
        void semesterStart() {
            OffsetDateTime at = OffsetDateTime.of(
                    2026, 9, 3, 12, 0, 0, 0, OffsetDateTime.now().getOffset());
            RefreshTarget target = new RefreshTarget(1L, HANDLE, 1L, 1L, LocalDate.of(2026, 9, 1), null);

            assertThat(refresher.floorOf(target, at))
                    .isEqualTo(LocalDate.of(2026, 9, 1)
                            .atStartOfDay(ZoneId.systemDefault())
                            .toInstant());
        }
    }
}
