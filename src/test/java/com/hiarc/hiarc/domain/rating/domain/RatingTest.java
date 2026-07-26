package com.hiarc.hiarc.domain.rating.domain;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.LocalDate;
import java.time.LocalDateTime;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

/**
 * {@link Rating} 엔티티 단위 테스트.
 *
 * <p>디비전 경계, 스트릭 완성 조건, 서비스 일자 06시 경계를 검증한다. {@code currentServiceDate()} 는 {@code now()} 의존이므로 직접
 * 단언하지 않고, 파라미터 버전 {@link Rating#calculateServiceDate(LocalDateTime)} 만 테스트한다(계획 함정 #3).
 */
class RatingTest {

    @Nested
    @DisplayName("updateTierAndDivision() 디비전 경계")
    class UpdateTierAndDivision {

        @Test
        @DisplayName("UNRATED는 DIV_3")
        void unrated_div3() {
            Rating rating = Rating.createEmptyRating();
            rating.updateTierAndDivision(Tier.UNRATED);

            assertThat(rating.getTier()).isEqualTo(Tier.UNRATED);
            assertThat(rating.getDivision()).isEqualTo(Division.DIV_3);
        }

        @Test
        @DisplayName("SILVER_1(GOLD_5 직전)은 DIV_3")
        void silver1_div3() {
            Rating rating = Rating.createEmptyRating();
            rating.updateTierAndDivision(Tier.SILVER_1);

            assertThat(rating.getDivision()).isEqualTo(Division.DIV_3);
        }

        @Test
        @DisplayName("GOLD_5(DIV_2 하한 경계)은 DIV_2")
        void gold5_div2() {
            Rating rating = Rating.createEmptyRating();
            rating.updateTierAndDivision(Tier.GOLD_5);

            assertThat(rating.getDivision()).isEqualTo(Division.DIV_2);
        }

        @Test
        @DisplayName("GOLD_1(PLATINUM_5 직전)은 DIV_2")
        void gold1_div2() {
            Rating rating = Rating.createEmptyRating();
            rating.updateTierAndDivision(Tier.GOLD_1);

            assertThat(rating.getDivision()).isEqualTo(Division.DIV_2);
        }

        @Test
        @DisplayName("PLATINUM_5(DIV_1 하한 경계)은 DIV_1")
        void platinum5_div1() {
            Rating rating = Rating.createEmptyRating();
            rating.updateTierAndDivision(Tier.PLATINUM_5);

            assertThat(rating.getDivision()).isEqualTo(Division.DIV_1);
        }

        @Test
        @DisplayName("RUBY_1(최고 티어)은 DIV_1")
        void ruby1_div1() {
            Rating rating = Rating.createEmptyRating();
            rating.updateTierAndDivision(Tier.RUBY_1);

            assertThat(rating.getDivision()).isEqualTo(Division.DIV_1);
        }
    }

    @Nested
    @DisplayName("getRequireScoreForDailyStreak() 분기")
    class RequireScoreForDailyStreak {

        @Test
        @DisplayName("PLATINUM 이상은 GOLD_5 레이팅을 요구한다")
        void platinum_requiresGold5Rating() {
            Rating rating = Rating.createEmptyRating();
            rating.updateTierAndDivision(Tier.PLATINUM_5);

            assertThat(rating.getRequireScoreForDailyStreak()).isEqualTo(Tier.GOLD_5.getTierRating());
        }

        @Test
        @DisplayName("GOLD 대는 SILVER_5 레이팅을 요구한다")
        void gold_requiresSilver5Rating() {
            Rating rating = Rating.createEmptyRating();
            rating.updateTierAndDivision(Tier.GOLD_5);

            assertThat(rating.getRequireScoreForDailyStreak()).isEqualTo(Tier.SILVER_5.getTierRating());
        }

        @Test
        @DisplayName("GOLD 미만은 BRONZE_5 레이팅을 요구한다")
        void belowGold_requiresBronze5Rating() {
            Rating rating = Rating.createEmptyRating();
            rating.updateTierAndDivision(Tier.SILVER_1);

            assertThat(rating.getRequireScoreForDailyStreak()).isEqualTo(Tier.BRONZE_5.getTierRating());
        }
    }

    @Nested
    @DisplayName("increaseScore() 스트릭 완성 조건")
    class IncreaseScore {

        @Test
        @DisplayName("요구 점수 이상 획득 시 일일 스트릭이 완성된다")
        void reachesThreshold_completesStreak() {
            Rating rating = Rating.createEmptyRating(); // UNRATED → 요구 점수 = BRONZE_5(1)

            rating.increaseScore(1);

            assertThat(rating.getDailyScore()).isEqualTo(1);
            assertThat(rating.getTotalScore()).isEqualTo(1);
            assertThat(rating.getStreak().getCurrentStreak()).isEqualTo(1);
            assertThat(rating.getStreak().isSolvedToday()).isTrue();
        }

        @Test
        @DisplayName("요구 점수 미만이면 스트릭이 완성되지 않는다")
        void belowThreshold_noStreak() {
            Rating rating = Rating.createEmptyRating();

            rating.increaseScore(0);

            assertThat(rating.getDailyScore()).isZero();
            assertThat(rating.getStreak().getCurrentStreak()).isZero();
            assertThat(rating.getStreak().isSolvedToday()).isFalse();
        }

        @Test
        @DisplayName("점수를 여러 번 획득해도 하루 스트릭은 한 번만 오른다(멱등)")
        void multipleGains_streakCountsOnce() {
            Rating rating = Rating.createEmptyRating();

            rating.increaseScore(1);
            rating.increaseScore(2);

            assertThat(rating.getTotalScore()).isEqualTo(3);
            assertThat(rating.getDailyScore()).isEqualTo(3);
            assertThat(rating.getStreak().getCurrentStreak()).isEqualTo(1);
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
