package com.hiarc.hiarc.domain.rating.domain.service;

import static org.assertj.core.api.Assertions.assertThat;

import com.hiarc.hiarc.domain.member.domain.MemberV3;
import com.hiarc.hiarc.domain.rating.domain.Event;
import com.hiarc.hiarc.domain.rating.domain.EventScoreV3;
import com.hiarc.hiarc.domain.rating.domain.RatingV3;
import com.hiarc.hiarc.domain.rating.domain.Season;
import com.hiarc.hiarc.domain.rating.domain.SeasonScoreV3;
import com.hiarc.hiarc.domain.rating.domain.SolvedActivity;
import com.hiarc.hiarc.domain.rating.domain.SolvedActivity.Kind;
import com.hiarc.hiarc.domain.rating.domain.SolvedProblemV3;
import com.hiarc.hiarc.domain.rating.domain.Tier;
import com.hiarc.hiarc.support.fixture.MemberFixture;
import java.time.LocalDateTime;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/** {@link SolvedProblemScoringPolicy} 단위 테스트. */
class SolvedProblemScoringPolicyTest {

    private static final OffsetDateTime T0 = OffsetDateTime.of(2026, 3, 2, 9, 0, 0, 0, ZoneOffset.ofHours(9));

    private final SolvedProblemScoringPolicy policy = new SolvedProblemScoringPolicy();

    private MemberV3 member;
    private RatingV3 rating;

    @BeforeEach
    void setUp() {
        member = MemberFixture.regularNamed("회원");
        rating = RatingV3.createFor(member);
    }

    private static SolvedActivity solved(long eventId, int problemId, int level, OffsetDateTime at) {
        return new SolvedActivity(Kind.SOLVED, eventId, at, problemId, "", level, false, problemId);
    }

    private static SolvedActivity unsolved(long eventId, int problemId, OffsetDateTime at) {
        return new SolvedActivity(Kind.UNSOLVED, eventId, at, problemId, "", 0, false, problemId);
    }

    private static Event eventWithMultiplier(int multiplier) {
        LocalDateTime now = LocalDateTime.now();
        return Event.createEvent("이벤트", multiplier, now.minusDays(1), now.plusDays(1), null);
    }

    private static Season season() {
        LocalDateTime now = LocalDateTime.now();
        return Season.createSeason("시즌", now.minusDays(1), now.plusDays(30), null);
    }

    @Test
    @DisplayName("새로 푼 문제는 원장 행을 만들고 난이도의 티어 레이팅만큼 더한다")
    void recordsNewProblem() {
        SolvedProblemScoringPolicy.Result result =
                policy.apply(rating, null, null, List.of(solved(1L, 1000, Tier.GOLD_4.getLevel(), T0)), List.of());

        assertThat(result.recorded()).hasSize(1);
        assertThat(result.recorded().getFirst().getPoints()).isEqualTo(Tier.GOLD_4.getTierRating());
        assertThat(result.recorded().getFirst().getMember()).isSameAs(member);
        assertThat(result.pointsAdded()).isEqualTo(14);
        assertThat(rating.getTotalScore()).isEqualTo(14);
        assertThat(rating.getDailyScore()).isEqualTo(14);
    }

    @Test
    @DisplayName("난이도 0(Unrated) 문제도 1점이다 — v2 와 같다")
    void unratedProblemGivesOnePoint() {
        SolvedProblemScoringPolicy.Result result =
                policy.apply(rating, null, null, List.of(solved(1L, 1000, 0, T0)), List.of());

        assertThat(result.pointsAdded()).isEqualTo(1);
    }

    @Test
    @DisplayName("원장에 이미 있는 문제는 점수를 더하지 않는다 — 같은 이벤트를 두 번 읽어도 한 번만 오른다")
    void skipsProblemAlreadyInLedger() {
        SolvedActivity first = solved(1L, 1000, 12, T0);
        SolvedProblemV3 existing = SolvedProblemV3.record(member, first, 14);

        SolvedProblemScoringPolicy.Result result = policy.apply(rating, null, null, List.of(first), List.of(existing));

        assertThat(result.recorded()).isEmpty();
        assertThat(result.pointsAdded()).isZero();
        assertThat(rating.getTotalScore()).isZero();
    }

    @Test
    @DisplayName("같은 문제가 한 묶음에 두 번 나와도 한 번만 더한다")
    void countsDuplicateInBatchOnce() {
        SolvedProblemScoringPolicy.Result result = policy.apply(
                rating,
                null,
                null,
                List.of(solved(1L, 1000, 5, T0), solved(2L, 1000, 5, T0.plusMinutes(1))),
                List.of());

        assertThat(result.recorded()).hasSize(1);
        assertThat(result.recorded().getFirst().getFeedEventId())
                .as("먼저 푼 이벤트가 남는다")
                .isEqualTo(1L);
        assertThat(result.pointsAdded()).isEqualTo(5);
    }

    @Test
    @DisplayName("subId 가 다르면 다른 문제다")
    void subIdDistinguishesProblems() {
        SolvedActivity main = new SolvedActivity(Kind.SOLVED, 1L, T0, 1000, "", 5, false, 1000);
        SolvedActivity sub = new SolvedActivity(Kind.SOLVED, 2L, T0, 1000, "a", 5, false, null);

        SolvedProblemScoringPolicy.Result result = policy.apply(rating, null, null, List.of(main, sub), List.of());

        assertThat(result.recorded()).hasSize(2);
    }

    @Test
    @DisplayName("이벤트 중이면 배율을 곱한 값을 이벤트·시즌·레이팅에 같이 더한다")
    void appliesEventMultiplierEverywhere() {
        SeasonScoreV3 seasonScore = SeasonScoreV3.createFor(season(), null);
        EventScoreV3 eventScore = EventScoreV3.createFor(eventWithMultiplier(2), null);

        SolvedProblemScoringPolicy.Result result = policy.apply(
                rating, seasonScore, eventScore, List.of(solved(1L, 1000, Tier.GOLD_5.getLevel(), T0)), List.of());

        assertThat(result.recorded().getFirst().getPoints())
                .as("원장에는 배율을 곱한 값이 남는다")
                .isEqualTo(24);
        assertThat(eventScore.getScore()).isEqualTo(24);
        assertThat(seasonScore.getScore()).isEqualTo(24);
        assertThat(rating.getTotalScore()).isEqualTo(24);
    }

    @Test
    @DisplayName("시즌만 진행 중이면 시즌과 레이팅에 더한다")
    void seasonOnly() {
        SeasonScoreV3 seasonScore = SeasonScoreV3.createFor(season(), null);

        policy.apply(rating, seasonScore, null, List.of(solved(1L, 1000, 6, T0)), List.of());

        assertThat(seasonScore.getScore()).isEqualTo(6);
        assertThat(rating.getTotalScore()).isEqualTo(6);
    }

    @Test
    @DisplayName("일일 점수가 임계에 닿으면 스트릭을 채운다")
    void completesDailyStreak() {
        policy.apply(rating, null, null, List.of(solved(1L, 1000, 1, T0)), List.of());

        assertThat(rating.getStreak().isSolvedToday()).isTrue();
    }

    @Test
    @DisplayName("unsolved 는 원장 행에 시각만 남기고 점수는 빼지 않는다")
    void unsolvedMarksWithoutDeduction() {
        SolvedActivity first = solved(1L, 1000, 12, T0);
        SolvedProblemV3 existing = SolvedProblemV3.record(member, first, 14);
        rating.increaseScore(14);

        SolvedProblemScoringPolicy.Result result =
                policy.apply(rating, null, null, List.of(unsolved(2L, 1000, T0.plusDays(1))), List.of(existing));

        assertThat(existing.getUnsolvedAt()).isEqualTo(T0.plusDays(1));
        assertThat(result.recorded()).isEmpty();
        assertThat(rating.getTotalScore()).isEqualTo(14);
    }

    @Test
    @DisplayName("같은 묶음에서 푼 뒤 취소된 문제도 원장에 남고 점수는 그대로다")
    void solvedThenUnsolvedInSameBatch() {
        SolvedProblemScoringPolicy.Result result = policy.apply(
                rating, null, null, List.of(solved(1L, 1000, 5, T0), unsolved(2L, 1000, T0.plusMinutes(5))), List.of());

        assertThat(result.recorded()).hasSize(1);
        assertThat(result.recorded().getFirst().getUnsolvedAt()).isEqualTo(T0.plusMinutes(5));
        assertThat(result.pointsAdded()).isEqualTo(5);
    }

    @Test
    @DisplayName("원장에 없는 문제의 unsolved 는 건너뛴다 — 반영 하한보다 먼저 푼 문제다")
    void ignoresUnsolvedOfUnknownProblem() {
        SolvedProblemScoringPolicy.Result result =
                policy.apply(rating, null, null, List.of(unsolved(2L, 1000, T0)), List.of());

        assertThat(result.recorded()).isEmpty();
        assertThat(result.pointsAdded()).isZero();
    }

    @Test
    @DisplayName("취소됐던 문제를 다시 풀면 표시만 지우고 점수는 다시 더하지 않는다")
    void resolveClearsMarkOnly() {
        SolvedActivity first = solved(1L, 1000, 12, T0);
        SolvedProblemV3 existing = SolvedProblemV3.record(member, first, 14);
        existing.markUnsolved(T0.plusDays(1));

        SolvedProblemScoringPolicy.Result result =
                policy.apply(rating, null, null, List.of(solved(3L, 1000, 12, T0.plusDays(2))), List.of(existing));

        assertThat(existing.getUnsolvedAt()).isNull();
        assertThat(result.pointsAdded()).isZero();
    }
}
