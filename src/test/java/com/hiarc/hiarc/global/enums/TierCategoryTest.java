package com.hiarc.hiarc.global.enums;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.hiarc.hiarc.global.common.apiPayload.code.status.ErrorStatus;
import com.hiarc.hiarc.global.common.exception.GeneralException;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

/** {@link TierCategory} 단위 테스트. */
class TierCategoryTest {

    @Nested
    @DisplayName("fromLeveltoTierRating() 변환")
    class FromLevelToTierRating {

        @Test
        @DisplayName("최소 레벨(0, Unrated)은 티어 레이팅 1")
        void unrated_returnsOne() {
            assertThat(TierCategory.fromLeveltoTierRating(0)).isEqualTo(1);
        }

        @Test
        @DisplayName("중간 레벨(11, Gold 5)은 티어 레이팅 12")
        void gold5_returnsTwelve() {
            assertThat(TierCategory.fromLeveltoTierRating(11)).isEqualTo(12);
        }

        @Test
        @DisplayName("최대 레벨(30, Ruby 1)은 티어 레이팅 80")
        void ruby1_returnsEighty() {
            assertThat(TierCategory.fromLeveltoTierRating(30)).isEqualTo(80);
        }

        @Test
        @DisplayName("존재하지 않는 레벨이면 TIER_LEVEL_INVALID")
        void unknownLevel_throws() {
            assertThatThrownBy(() -> TierCategory.fromLeveltoTierRating(31))
                    .isInstanceOf(GeneralException.class)
                    .extracting(e -> ((GeneralException) e).getCode())
                    .isEqualTo(ErrorStatus.TIER_LEVEL_INVALID);
        }
    }

    @Test
    @DisplayName("레벨·티어명·티어 레이팅 속성 노출")
    void exposesAttributes() {
        assertThat(TierCategory.GOLD_5.getLevel()).isEqualTo(11);
        assertThat(TierCategory.GOLD_5.getTier()).isEqualTo("Gold 5");
        assertThat(TierCategory.GOLD_5.getTierRating()).isEqualTo(12);
    }
}
