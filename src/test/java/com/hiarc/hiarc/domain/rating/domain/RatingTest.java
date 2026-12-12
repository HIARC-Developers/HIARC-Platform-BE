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
 * <p>디비전 경계, 스트릭 완성 조건, 서비스 일자 06시 경계를 검증한다. {@code currentServiceDate()} 는 {@code now()} 의존이므로 직접
 * 단언하지 않고, 파라미터 버전 {@link Rating#calculateServiceDate(LocalDateTime)} 만 테스트한다(계획 함정 #3).
 *
 * <p><b>32개 티어 전수 고정</b>({@link AllTiers})은 {@code Tier.toDivision()} 통합의 <b>선행 안전망</b>이다. 임계값 3분기가
 * {@link Rating#updateTierAndDivision(Tier)} 과 {@link SeasonScore#updateDivision(Tier)} 두 곳에 중복돼 있어, 한 벌로
 * 합치기 전에 현행 동작을 티어 단위로 못박는다. 통합 후에도 이 테스트는 <b>수정 없이</b> 통과해야 한다.
 */
class RatingTest {

    /**
     * 티어 → 디비전 기대값 (현행 동작 고정).
     *
     * <p>프로덕션의 {@code >=} 비교를 그대로 옮겨 적으면 같은 실수를 함께 하게 되므로, <b>32개 상수를 하나씩 열거</b>한다. {@code default}
     * 절이 없어 티어가 추가되면 <b>컴파일이 깨진다</b> — 새 티어의 디비전을 누락한 채 통과하는 일이 없다.
     *
     * <p>{@link SeasonScoreTest} 가 같은 표를 재사용한다 — 두 구현이 이 표 하나에 함께 묶인다.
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
    @DisplayName("32개 티어 전수 고정 (Tier.toDivision() 통합 전 안전망)")
    class AllTiers {

        @ParameterizedTest(name = "{0}")
        @EnumSource(Tier.class)
        @DisplayName("모든 티어의 디비전이 고정된다")
        void division_isPinnedForEveryTier(Tier tier) {
            Rating rating = Rating.createEmptyRating();
            // createEmptyRating() 의 초기값이 DIV_3 이라, DIV_3 기대 케이스가
            // "아무것도 안 해도 통과" 하는 것을 막으려고 먼저 DIV_1 로 오염시킨다.
            rating.updateTierAndDivision(Tier.RUBY_1);

            rating.updateTierAndDivision(tier);

            assertThat(rating.getTier()).isEqualTo(tier);
            assertThat(rating.getDivision()).isEqualTo(expectedDivision(tier));
        }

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
