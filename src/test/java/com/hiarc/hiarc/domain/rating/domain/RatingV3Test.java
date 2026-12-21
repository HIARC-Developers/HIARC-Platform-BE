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

/**
 * {@link RatingV3} 엔티티 단위 테스트.
 *
 * <p>일일 스트릭 요구 점수는 {@link #expectedRequireScore(Tier)} 리터럴 표와 32개 티어 전부를 직접 대조한다. 구 {@code Rating}
 * 의 임계값도 {@code RatingTest} 가 같은 표로 확인한다.
 */
class RatingV3Test {

    private static final OffsetDateTime T0 = OffsetDateTime.of(2026, 3, 2, 9, 0, 0, 0, ZoneOffset.ofHours(9));

    private static RatingV3 newRating() {
        return RatingV3.createFor(MemberFixture.regularNamed("회원"));
    }

    /**
     * 티어 → 일일 스트릭 요구 점수 기대값 (현행 동작 고정).
     *
     * <p>값은 각각 {@code BRONZE_5.tierRating}=1 · {@code SILVER_5.tierRating}=6 · {@code GOLD_5.tierRating}=12 와
     * 같지만, <b>일부러 리터럴로 적는다</b> — {@code Tier} 의 {@code tierRating} 이 바뀌면 이 테스트가 실패해서 알려 줘야 하기 때문이다.
     * (getter 로 기대값을 만들면 함께 바뀌어 아무것도 검증하지 못한다.) {@code default} 절이 없어 티어가 추가되면 컴파일이 깨진다.
     *
     * <p>주의: 디비전과 경계가 같아 보이지만 <b>성격이 다르다</b> — 이쪽 반환값은 {@code Tier.tierRating} 이라 M1-2 의
     * {@code toDivision()} 통합 대상이 아니다(§2.3).
     */
    static int expectedRequireScore(Tier tier) {
        return switch (tier) {
            case UNRATED,
                    BRONZE_5,
                    BRONZE_4,
                    BRONZE_3,
                    BRONZE_2,
                    BRONZE_1,
                    SILVER_5,
                    SILVER_4,
                    SILVER_3,
                    SILVER_2,
                    SILVER_1 -> 1;
            case GOLD_5, GOLD_4, GOLD_3, GOLD_2, GOLD_1 -> 6;
            case PLATINUM_5,
                    PLATINUM_4,
                    PLATINUM_3,
                    PLATINUM_2,
                    PLATINUM_1,
                    DIAMOND_5,
                    DIAMOND_4,
                    DIAMOND_3,
                    DIAMOND_2,
                    DIAMOND_1,
                    RUBY_5,
                    RUBY_4,
                    RUBY_3,
                    RUBY_2,
                    RUBY_1,
                    MASTER -> 12;
        };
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
        @EnumSource(Tier.class)
        @DisplayName("32개 티어 전부에서 expectedRequireScore 리터럴 표와 같다")
        void matchesLiteralTableForEveryTier(Tier tier) {
            RatingV3 rating = newRating();
            rating.updateTier(tier, null);

            assertThat(rating.getRequireScoreForDailyStreak()).isEqualTo(expectedRequireScore(tier));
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
