package com.hiarc.hiarc.domain.rating.domain;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.LocalDate;
import java.time.LocalDateTime;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;

/**
 * {@link Rating} 엔티티 단위 테스트.
 *
 * <p>서비스 일자 06시 경계와 일일 스트릭 요구 점수를 검증한다. {@code currentServiceDate()} 는 {@code now()} 의존이므로 직접
 * 단언하지 않고, 파라미터 버전 {@link Rating#calculateServiceDate(LocalDateTime)} 만 테스트한다(계획 함정 #3).
 *
 * <p>{@link #expectedRequireScore(Tier)} 리터럴 표(32개 티어 전부를 {@link AllTiers} 가 대조)는 현역 {@code RatingV3} 임계값
 * 체인의 끝이다. {@code RatingV3Test} 는 대표 티어에서 {@link RatingV2} 와, {@code RatingV2Test} 는 32개 티어 전부에서 구
 * {@link Rating} 과 임계값을 비교하므로, 임계값을 리터럴과 직접 맞대는 곳은 여기뿐이다. 구 {@code Rating} 을 지울 때는 이 리터럴
 * 대조를 {@code RatingV3Test} 로 옮겨야 한다.
 */
class RatingTest {

    /**
     * 티어 → 디비전 기대값 (현행 동작 고정).
     *
     * <p>프로덕션의 {@code >=} 비교를 그대로 옮겨 적으면 같은 실수를 함께 하게 되므로, <b>32개 상수를 하나씩 열거</b>한다. {@code default}
     * 절이 없어 티어가 추가되면 <b>컴파일이 깨진다</b> — 새 티어의 디비전을 누락한 채 통과하는 일이 없다.
     *
     * <p>{@code TierTest} · {@code RatingV3Test} · {@code SeasonScoreV3Test} 가 같은 표를 재사용한다. 이 클래스 자신은 더 이상
     * 쓰지 않고, 디비전 전수 고정은 {@code TierTest.ToDivision} 이 맡는다.
     */
    static Division expectedDivision(Tier tier) {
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
                    SILVER_1 -> Division.DIV_3;
            case GOLD_5, GOLD_4, GOLD_3, GOLD_2, GOLD_1 -> Division.DIV_2;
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
                    MASTER -> Division.DIV_1;
        };
    }

    /**
     * 티어 → 일일 스트릭 요구 점수 기대값 (현행 동작 고정).
     *
     * <p>값은 각각 {@code BRONZE_5.tierRating}=1 · {@code SILVER_5.tierRating}=6 · {@code GOLD_5.tierRating}=12 와
     * 같지만, <b>일부러 리터럴로 적는다</b> — {@code Tier} 의 {@code tierRating} 이 바뀌면 이 테스트가 실패해서 알려 줘야 하기 때문이다.
     * (getter 로 기대값을 만들면 함께 바뀌어 아무것도 검증하지 못한다.)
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
    @DisplayName("32개 티어 전수 고정 (일일 스트릭 요구 점수 리터럴)")
    class AllTiers {

        @ParameterizedTest(name = "{0}")
        @EnumSource(Tier.class)
        @DisplayName("모든 티어의 일일 스트릭 요구 점수가 고정된다")
        void requireScore_isPinnedForEveryTier(Tier tier) {
            Rating rating = Rating.createEmptyRating();
            rating.updateTierAndDivision(tier);

            assertThat(rating.getRequireScoreForDailyStreak()).isEqualTo(expectedRequireScore(tier));
        }
    }

    @Nested
    @DisplayName("calculateServiceDate() 06시 경계")
    class CalculateServiceDate {

        @Test
        @DisplayName("06:00은 당일로 간주한다")
        void at6am_sameDay() {
            LocalDateTime at6 = LocalDateTime.of(2025, 3, 10, 6, 0);

            assertThat(Rating.calculateServiceDate(at6)).isEqualTo(LocalDate.of(2025, 3, 10));
        }

        @Test
        @DisplayName("05:59는 전일로 간주한다")
        void at559am_previousDay() {
            LocalDateTime at559 = LocalDateTime.of(2025, 3, 10, 5, 59);

            assertThat(Rating.calculateServiceDate(at559)).isEqualTo(LocalDate.of(2025, 3, 9));
        }

        @Test
        @DisplayName("자정(00:00)은 전일로 간주한다")
        void atMidnight_previousDay() {
            LocalDateTime midnight = LocalDateTime.of(2025, 3, 10, 0, 0);

            assertThat(Rating.calculateServiceDate(midnight)).isEqualTo(LocalDate.of(2025, 3, 9));
        }

        @Test
        @DisplayName("23:59는 당일로 간주한다")
        void lateNight_sameDay() {
            LocalDateTime late = LocalDateTime.of(2025, 3, 10, 23, 59);

            assertThat(Rating.calculateServiceDate(late)).isEqualTo(LocalDate.of(2025, 3, 10));
        }
    }
}
