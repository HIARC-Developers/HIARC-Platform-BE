package com.hiarc.hiarc.domain.rating.domain;

import static org.assertj.core.api.Assertions.assertThat;

import com.hiarc.hiarc.support.fixture.LegacyFixture;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;

/**
 * {@link RatingV2} 엔티티 단위 테스트.
 *
 * <p>구 {@link Rating} 에서 이식한 스트릭 임계가 <b>같은 결과</b>를 내는지와 시즌 중 디비전 동결 규칙을 고정한다. 임계 비교는
 * {@code RatingV3Test}(v3 = v2) → 이 클래스(v2 = 구 Rating) → {@code RatingTest}(구 Rating = 리터럴)로 이어지는 체인의 가운데
 * 고리다.
 */
class RatingV2Test {

    @Nested
    @DisplayName("updateTierWithFrozenDivision")
    class UpdateTierWithFrozenDivision {

        @Test
        @DisplayName("티어는 갱신하되 디비전은 시즌 스냅샷 값으로 동결한다")
        void freezesDivisionToSeasonSnapshot() {
            RatingV2 rating = RatingV2.createFor(LegacyFixture.member("회원"));

            rating.updateTierWithFrozenDivision(Tier.RUBY_1, Division.DIV_3);

            assertThat(rating.getTier()).isEqualTo(Tier.RUBY_1);
            assertThat(rating.getDivision())
                    .as("디비전은 시즌 동안 바뀌면 안 된다 — 티어 기준이면 DIV_1 이 됐을 것이다")
                    .isEqualTo(Division.DIV_3);
        }

        @Test
        @DisplayName("스냅샷이 null 이면 기존 디비전을 유지한다 — NOT NULL 컬럼을 비우지 않는다")
        void keepsDivisionWhenSnapshotIsNull() {
            RatingV2 rating = RatingV2.createFor(LegacyFixture.member("회원"));

            rating.updateTierWithFrozenDivision(Tier.RUBY_1, null);

            assertThat(rating.getTier()).isEqualTo(Tier.RUBY_1);
            assertThat(rating.getDivision()).isEqualTo(Division.DIV_3);
        }
    }

    @Nested
    @DisplayName("getRequireScoreForDailyStreak")
    class RequireScoreForDailyStreak {

        /** 구 {@code Rating} 과 임계 3분기가 동일해야 한다. 티어별로 전수 비교한다. */
        @ParameterizedTest(name = "{0}")
        @EnumSource(Tier.class)
        @DisplayName("모든 티어에서 구 Rating 과 같은 임계값을 낸다")
        void sameThresholdAsLegacy(Tier tier) {
            RatingV2 v2 = RatingV2.createFor(LegacyFixture.member("회원"));
            v2.updateTierAndDivision(tier);

            Rating legacy = Rating.createEmptyRating();
            legacy.updateTierAndDivision(tier);

            assertThat(v2.getRequireScoreForDailyStreak()).isEqualTo(legacy.getRequireScoreForDailyStreak());
        }
    }
}
