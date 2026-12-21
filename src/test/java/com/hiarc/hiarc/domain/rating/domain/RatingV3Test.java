package com.hiarc.hiarc.domain.rating.domain;

import static org.assertj.core.api.Assertions.assertThat;

import com.hiarc.hiarc.domain.member.domain.MemberV3;
import com.hiarc.hiarc.support.fixture.MemberFixture;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;

/** {@link RatingV3} 엔티티 단위 테스트. 점수 규칙은 {@link RatingV2} 와 같은 결과를 내야 한다. */
class RatingV3Test {

    private static final OffsetDateTime T0 = OffsetDateTime.of(2026, 3, 2, 9, 0, 0, 0, ZoneOffset.ofHours(9));

    private static RatingV3 newRating() {
        return RatingV3.createFor(MemberFixture.regularNamed("회원"));
    }

    @Nested
    @DisplayName("createFor")
    class CreateFor {

        @Test
        @DisplayName("UNRATED · DIV_3 · 점수 0 이고 갱신 상태는 모두 비어 있다")
        void initialState() {
            MemberV3 member = MemberFixture.regularNamed("회원");

            RatingV3 rating = RatingV3.createFor(member);

            assertThat(rating.getMember()).isSameAs(member);
            assertThat(rating.getTier()).isEqualTo(Tier.UNRATED);
            assertThat(rating.getDivision()).isEqualTo(Division.DIV_3);
            assertThat(rating.getTotalScore()).isZero();
            assertThat(rating.getDailyScore()).isZero();
            assertThat(rating.getStreak().getCurrentStreak()).isZero();
            assertThat(rating.getLastSolvedCount()).isNull();
            assertThat(rating.getFeedCursorEventId()).isNull();
            assertThat(rating.getFeedCursorAt()).isNull();
            assertThat(rating.getLastRefreshedAt()).isNull();
        }
    }

    @Nested
    @DisplayName("updateTier")
    class UpdateTier {

        @ParameterizedTest(name = "{0}")
        @EnumSource(
                value = Tier.class,
                names = {"UNRATED", "SILVER_1", "GOLD_5", "GOLD_1", "PLATINUM_5", "MASTER"})
        @DisplayName("시즌이 아니면 디비전이 티어를 따라간다 — 대표 티어에서 expectedDivision 표와 같다")
        void followsTierWithoutSeason(Tier tier) {
            RatingV3 rating = newRating();

            rating.updateTier(tier, null);

            assertThat(rating.getTier()).isEqualTo(tier);
            assertThat(rating.getDivision()).isEqualTo(RatingTest.expectedDivision(tier));
        }

        @Test
        @DisplayName("시즌 중이면 디비전은 시즌 스냅샷에 묶인다")
        void freezesDivisionDuringSeason() {
            RatingV3 rating = newRating();

            rating.updateTier(Tier.RUBY_1, Division.DIV_3);

            assertThat(rating.getTier()).isEqualTo(Tier.RUBY_1);
            assertThat(rating.getDivision()).isEqualTo(Division.DIV_3);
        }

        @Test
        @DisplayName("시즌이 끝난 뒤 첫 갱신에서 티어 기준 디비전으로 따라잡는다")
        void catchesUpAfterSeason() {
            RatingV3 rating = newRating();
            rating.updateTier(Tier.RUBY_1, Division.DIV_3);

            rating.updateTier(Tier.RUBY_1, null);

            assertThat(rating.getDivision()).isEqualTo(Division.DIV_1);
        }
    }

    @Nested
    @DisplayName("increaseScore")
    class IncreaseScore {

        @Test
        @DisplayName("일일 점수와 총점이 함께 오른다")
        void bothScoresIncrease() {
            RatingV3 rating = newRating();

            rating.increaseScore(3);
            rating.increaseScore(4);

            assertThat(rating.getDailyScore()).isEqualTo(7);
            assertThat(rating.getTotalScore()).isEqualTo(7);
        }

        @Test
        @DisplayName("일일 임계에 닿으면 오늘 스트릭을 채운다")
        void completesStreakAtThreshold() {
            RatingV3 rating = newRating();

            rating.increaseScore(rating.getRequireScoreForDailyStreak());

            assertThat(rating.getStreak().isSolvedToday()).isTrue();
            assertThat(rating.getStreak().getCurrentStreak()).isEqualTo(1);
        }

        @Test
        @DisplayName("임계 미만이면 스트릭을 채우지 않는다")
        void doesNotCompleteBelowThreshold() {
            RatingV3 rating = newRating();
            rating.updateTier(Tier.GOLD_5, null);

            rating.increaseScore(rating.getRequireScoreForDailyStreak() - 1);

            assertThat(rating.getStreak().isSolvedToday()).isFalse();
        }
    }

    @Nested
    @DisplayName("getRequireScoreForDailyStreak")
    class RequireScoreForDailyStreak {

        @ParameterizedTest(name = "{0}")
        @EnumSource(
                value = Tier.class,
                names = {"UNRATED", "SILVER_1", "GOLD_5", "GOLD_1", "PLATINUM_5", "RUBY_1"})
        @DisplayName("임계 경계 양쪽과 UNRATED·RUBY_1 에서 RatingV2 와 같은 임계값을 낸다")
        void sameThresholdAsV2(Tier tier) {
            RatingV3 v3 = newRating();
            v3.updateTier(tier, null);
            RatingV2 v2 = RatingV2.createFor(null);
            v2.updateTierAndDivision(tier);

            assertThat(v3.getRequireScoreForDailyStreak()).isEqualTo(v2.getRequireScoreForDailyStreak());
        }

        @Test
        @DisplayName("Master 는 Platinum 이상과 같은 임계다")
        void masterUsesTopThreshold() {
            RatingV3 rating = newRating();
            rating.updateTier(Tier.MASTER, null);

            assertThat(rating.getRequireScoreForDailyStreak()).isEqualTo(Tier.GOLD_5.getTierRating());
        }
    }

    @Nested
    @DisplayName("isSolvedCountUnchanged")
    class SolvedCountUnchanged {

        @Test
        @DisplayName("처음 관측하는 회원은 바뀐 것으로 본다 — 반영 하한까지 피드를 읽어야 한다")
        void firstObservationIsChanged() {
            assertThat(newRating().isSolvedCountUnchanged(0)).isFalse();
        }

        @Test
        @DisplayName("지난번과 같으면 그대로다")
        void sameCount() {
            RatingV3 rating = newRating();
            rating.observeSolvedCount(120);

            assertThat(rating.isSolvedCountUnchanged(120)).isTrue();
            assertThat(rating.isSolvedCountUnchanged(121)).isFalse();
        }
    }

    @Nested
    @DisplayName("moveFeedCursor")
    class MoveFeedCursor {

        @Test
        @DisplayName("빈 커서는 주어진 이벤트로 정해진다")
        void setsFromNull() {
            RatingV3 rating = newRating();

            rating.moveFeedCursor(10L, T0);

            assertThat(rating.getFeedCursorEventId()).isEqualTo(10L);
            assertThat(rating.getFeedCursorAt()).isEqualTo(T0);
        }

        @Test
        @DisplayName("더 뒤 이벤트면 옮긴다")
        void movesForward() {
            RatingV3 rating = newRating();
            rating.moveFeedCursor(10L, T0);

            rating.moveFeedCursor(11L, T0.plusMinutes(1));

            assertThat(rating.getFeedCursorEventId()).isEqualTo(11L);
            assertThat(rating.getFeedCursorAt()).isEqualTo(T0.plusMinutes(1));
        }

        @Test
        @DisplayName("같거나 앞선 이벤트로는 되돌리지 않는다")
        void doesNotMoveBackward() {
            RatingV3 rating = newRating();
            rating.moveFeedCursor(10L, T0);

            rating.moveFeedCursor(10L, T0.plusMinutes(1));
            rating.moveFeedCursor(9L, T0.minusMinutes(1));

            assertThat(rating.getFeedCursorEventId()).isEqualTo(10L);
            assertThat(rating.getFeedCursorAt()).isEqualTo(T0);
        }
    }
}
