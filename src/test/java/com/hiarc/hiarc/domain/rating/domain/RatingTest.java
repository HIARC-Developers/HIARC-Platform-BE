package com.hiarc.hiarc.domain.rating.domain;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;

/**
 * {@link Rating} 엔티티 단위 테스트.
 *
 * <p>일일 스트릭 요구 점수의 리터럴 표는 {@code RatingV3Test.expectedRequireScore} 가 갖는다. {@link AllTiers} 는 구
 * {@link Rating} 이 같은 표와 맞는지만 본다.
 */
class RatingTest {

    @Nested
    @DisplayName("32개 티어 전수 고정 (일일 스트릭 요구 점수 리터럴)")
    class AllTiers {

        @ParameterizedTest(name = "{0}")
        @EnumSource(Tier.class)
        @DisplayName("모든 티어의 일일 스트릭 요구 점수가 고정된다")
        void requireScore_isPinnedForEveryTier(Tier tier) {
            Rating rating = Rating.createEmptyRating();
            rating.updateTierAndDivision(tier);

            assertThat(rating.getRequireScoreForDailyStreak()).isEqualTo(RatingV3Test.expectedRequireScore(tier));
        }
    }
}
