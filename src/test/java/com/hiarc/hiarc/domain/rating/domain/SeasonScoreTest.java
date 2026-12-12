package com.hiarc.hiarc.domain.rating.domain;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;

/**
 * {@link SeasonScore} 엔티티 단위 테스트.
 *
 * <p><b>존재 이유.</b> {@link SeasonScore#updateDivision(Tier)} 의 임계값 3분기는
 * {@link Rating#updateTierAndDivision(Tier)} 과 <b>글자까지 같은 코드가 한 벌 더</b> 있는 상태다. 이 중복을
 * {@code Tier.toDivision()} 한 곳으로 합치기 전에, <b>두 구현이 실제로 같은 답을 내는지</b>를 32개 티어 전부에 대해 먼저 확인해 못박는다.
 *
 * <p>통합 후에도 이 테스트는 <b>수정 없이</b> 통과해야 한다 — 그것이 통합이 동작을 바꾸지 않았다는 증거다.
 *
 * <p>기대값 표는 {@link RatingTest#expectedDivision(Tier)} 를 재사용한다. 표를 한 벌만 두어야 두 구현이 같은 기준에 묶인다.
 */
class SeasonScoreTest {

    /**
     * 검증 대상 {@link SeasonScore} 를 만든다.
     *
     * <p>{@code createSeasonScore} 가 {@code rating.getDivision()} 으로 초기 디비전을 잡으므로, {@code DIV_3} 기대
     * 케이스가 "아무것도 안 해도 통과" 하지 않도록 <b>DIV_1 상태에서 출발</b>시킨다.
     */
    private static SeasonScore seasonScoreStartingAtDiv1() {
        Rating rating = Rating.createEmptyRating();
        rating.updateTierAndDivision(Tier.RUBY_1);

        SeasonScore seasonScore = SeasonScore.createSeasonScore(null, rating);
        assertThat(seasonScore.getDivision()).isEqualTo(Division.DIV_1);
        return seasonScore;
    }

    @Nested
    @DisplayName("updateDivision() 32개 티어 전수 고정")
    class UpdateDivision {

        @ParameterizedTest(name = "{0}")
        @EnumSource(Tier.class)
        @DisplayName("모든 티어의 디비전이 고정된다")
        void division_isPinnedForEveryTier(Tier tier) {
            SeasonScore seasonScore = seasonScoreStartingAtDiv1();

            seasonScore.updateDivision(tier);

            assertThat(seasonScore.getDivision()).isEqualTo(RatingTest.expectedDivision(tier));
        }

        /**
         * 중복 제거의 전제 조건 — 두 구현이 <b>지금</b> 같은 답을 낸다는 사실 자체를 고정한다.
         *
         * <p>위 테스트와 겹쳐 보이지만 검증 대상이 다르다: 위는 "각자 표와 맞는가", 이것은 "서로 맞는가" 다. 둘 중 하나만 어긋나도 통합은
         * 동작 변경이 된다.
         */
        @ParameterizedTest(name = "{0}")
        @EnumSource(Tier.class)
        @DisplayName("Rating.updateTierAndDivision() 과 같은 디비전을 낸다")
        void division_matchesRatingImplementation(Tier tier) {
            Rating rating = Rating.createEmptyRating();
            rating.updateTierAndDivision(tier);

            SeasonScore seasonScore = seasonScoreStartingAtDiv1();
            seasonScore.updateDivision(tier);

            assertThat(seasonScore.getDivision())
                    .as("%s 에서 Rating 과 SeasonScore 의 디비전 산출이 어긋난다 — 통합 전에 사용자 판단이 필요하다", tier)
                    .isEqualTo(rating.getDivision());
        }
    }

    @Nested
    @DisplayName("디비전 경계")
    class DivisionBoundary {

        @Test
        @DisplayName("SILVER_1(GOLD_5 직전)은 DIV_3")
        void silver1_div3() {
            SeasonScore seasonScore = seasonScoreStartingAtDiv1();

            seasonScore.updateDivision(Tier.SILVER_1);

            assertThat(seasonScore.getDivision()).isEqualTo(Division.DIV_3);
        }

        @Test
        @DisplayName("GOLD_5(DIV_2 하한 경계)는 DIV_2")
        void gold5_div2() {
            SeasonScore seasonScore = seasonScoreStartingAtDiv1();

            seasonScore.updateDivision(Tier.GOLD_5);

            assertThat(seasonScore.getDivision()).isEqualTo(Division.DIV_2);
        }

        @Test
        @DisplayName("GOLD_1(PLATINUM_5 직전)은 DIV_2")
        void gold1_div2() {
            SeasonScore seasonScore = seasonScoreStartingAtDiv1();

            seasonScore.updateDivision(Tier.GOLD_1);

            assertThat(seasonScore.getDivision()).isEqualTo(Division.DIV_2);
        }

        @Test
        @DisplayName("PLATINUM_5(DIV_1 하한 경계)는 DIV_1")
        void platinum5_div1() {
            Rating rating = Rating.createEmptyRating();
            SeasonScore seasonScore = SeasonScore.createSeasonScore(null, rating); // DIV_3 에서 출발

            seasonScore.updateDivision(Tier.PLATINUM_5);

            assertThat(seasonScore.getDivision()).isEqualTo(Division.DIV_1);
        }
    }

    @Nested
    @DisplayName("createSeasonScore()")
    class CreateSeasonScore {

        @Test
        @DisplayName("생성 시점 rating 의 디비전을 그대로 복사한다 (아카이빙용 스냅샷)")
        void copiesDivisionFromRating() {
            Rating rating = Rating.createEmptyRating();
            rating.updateTierAndDivision(Tier.DIAMOND_1);

            SeasonScore seasonScore = SeasonScore.createSeasonScore(null, rating);

            assertThat(seasonScore.getDivision()).isEqualTo(Division.DIV_1);
            assertThat(seasonScore.getScore()).isZero();
            assertThat(seasonScore.getRating()).isSameAs(rating);
        }

        @Test
        @DisplayName("생성 후 rating 의 디비전이 바뀌어도 따라가지 않는다")
        void doesNotFollowRatingAfterCreation() {
            Rating rating = Rating.createEmptyRating();
            rating.updateTierAndDivision(Tier.DIAMOND_1);
            SeasonScore seasonScore = SeasonScore.createSeasonScore(null, rating);

            rating.updateTierAndDivision(Tier.BRONZE_5);

            assertThat(seasonScore.getDivision())
                    .as("시즌 시작 시점 스냅샷이므로 시즌 중 티어가 떨어져도 유지돼야 한다")
                    .isEqualTo(Division.DIV_1);
        }
    }

    @Nested
    @DisplayName("increaseScore() / updateRanking()")
    class ScoreAndRanking {

        @Test
        @DisplayName("점수가 누적된다")
        void accumulatesScore() {
            SeasonScore seasonScore = SeasonScore.createSeasonScore(null, Rating.createEmptyRating());

            seasonScore.increaseScore(5);
            seasonScore.increaseScore(3);

            assertThat(seasonScore.getScore()).isEqualTo(8);
        }

        @Test
        @DisplayName("순위가 갱신된다")
        void updatesRanking() {
            SeasonScore seasonScore = SeasonScore.createSeasonScore(null, Rating.createEmptyRating());

            seasonScore.updateRanking(3);

            assertThat(seasonScore.getRanking()).isEqualTo(3);
        }
    }
}
