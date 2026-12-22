package com.hiarc.hiarc.domain.rating.domain;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.hiarc.hiarc.global.common.apiPayload.code.status.ErrorStatus;
import com.hiarc.hiarc.global.common.exception.GeneralException;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;

class TierTest {

    @Nested
    @DisplayName("getTier() 레벨 → 티어 변환")
    class GetTier {

        @ParameterizedTest(name = "{0}")
        @EnumSource(
                value = Tier.class,
                names = {"UNRATED", "RUBY_1", "MASTER"})
        @DisplayName("첫 티어·문제 최대 티어·사용자 최대 티어가 자기 레벨로 조회된다")
        void boundaryTiersAreLookedUpByTheirLevel(Tier tier) {
            assertThat(Tier.getTier(tier.getLevel())).isSameAs(tier);
        }

        @Test
        @DisplayName("존재하지 않는 레벨이면 TIER_LEVEL_INVALID")
        void unknownLevel_throwsTierLevelInvalid() {
            assertThatThrownBy(() -> Tier.getTier(32))
                    .isInstanceOf(GeneralException.class)
                    .extracting(e -> ((GeneralException) e).getCode())
                    .isEqualTo(ErrorStatus.TIER_LEVEL_INVALID);
        }

        @Test
        @DisplayName("음수 레벨이면 TIER_LEVEL_INVALID")
        void negativeLevel_throwsTierLevelInvalid() {
            assertThatThrownBy(() -> Tier.getTier(-1))
                    .isInstanceOf(GeneralException.class)
                    .extracting(e -> ((GeneralException) e).getCode())
                    .isEqualTo(ErrorStatus.TIER_LEVEL_INVALID);
        }

        @Test
        @DisplayName("null 이면 TIER_LEVEL_INVALID (NPE 가 아니다)")
        void nullLevel_throwsTierLevelInvalid() {
            // getLevel().equals(null) 은 false 라 NPE 없이 순회를 마치고 도메인 예외 발생
            assertThatThrownBy(() -> Tier.getTier(null))
                    .isInstanceOf(GeneralException.class)
                    .extracting(e -> ((GeneralException) e).getCode())
                    .isEqualTo(ErrorStatus.TIER_LEVEL_INVALID);
        }
    }

    /**
     * 기대값은 리터럴로 작성. getter 로 만들면 상수와 함께 바뀌어 검증 불가.
     * 최소·중간 레벨은 {@code SolvedProblemScoringPolicyTest} 가 실제 점수 경로로 검증
     */
    @Nested
    @DisplayName("레벨 → 티어 레이팅 (구 TierCategory.fromLeveltoTierRating)")
    class LevelToTierRating {

        @Test
        @DisplayName("최대 레벨(30, Ruby 1)은 티어 레이팅 80")
        void ruby1_returnsEighty() {
            assertThat(Tier.getTier(30).getTierRating()).isEqualTo(80);
        }
    }

    /** solved.ac 사용자 {@code tier} 는 0~31. 기대값은 상수와 함께 바뀌지 않도록 리터럴로 작성 */
    @Nested
    @DisplayName("solved.ac Master(31)")
    class Master {

        @Test
        @DisplayName("레벨 31 은 MASTER 로 변환된다")
        void level31_isMaster() {
            Tier tier = Tier.getTier(31);

            assertThat(tier).isSameAs(Tier.MASTER);
            assertThat(tier.getLevel()).isEqualTo(31);
            assertThat(tier.getTier()).isEqualTo("Master");
        }
    }

    @Nested
    @DisplayName("속성 노출")
    class Attributes {

        @Test
        @DisplayName("티어 라벨은 우리 표기(아라비아 숫자)를 쓴다 — 'Gold III' 같은 로마 숫자 표기를 쓰지 않는다")
        void usesOwnLabelNotation() {
            assertThat(Tier.GOLD_3.getTier()).isEqualTo("Gold 3");
            assertThat(Tier.RUBY_1.getTier()).isEqualTo("Ruby 1");
            assertThat(Tier.PLATINUM_5.getTier()).isEqualTo("Platinum 5");
        }

        @ParameterizedTest(name = "{0}")
        @EnumSource(Tier.class)
        @DisplayName("레벨은 0~31 연속이고 중복이 없다")
        void levelsAreContiguous(Tier tier) {
            assertThat(tier.getLevel()).isEqualTo(tier.ordinal());
        }
    }

    /**
     * 미사용처럼 보여도 {@code UNRATED(0)} 삭제 금지. 티어를 아직 갱신하지 않은 회원의 초기 상태이자,
     * solved.ac 가 티어를 {@code null} 로 주는 회원을 {@code SolvedAcFacade} 가 0 으로 바꾼 값
     */
    @Nested
    @DisplayName("UNRATED(0) 존치 의도")
    class UnratedIsIntentionallyKept {

        @Test
        @DisplayName("UNRATED 는 레벨 0 이고 티어는 모두 32개다")
        void unratedIsLevelZero() {
            assertThat(Tier.UNRATED.getLevel()).isZero();
            assertThat(Tier.values()).hasSize(32);
        }
    }

    /**
     * 티어별 디비전 기대값. 프로덕션의 {@code >=} 비교를 옮겨 적으면 같은 실수를 반복하므로 32개 상수를 모두 열거.
     * {@code default} 절이 없어 새 티어를 누락하면 컴파일 오류 발생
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

    /** 32개 티어 전수 검증. {@code RatingV3}·{@code SeasonScoreV3} 테스트는 대표 티어만 확인 */
    @Nested
    @DisplayName("toDivision() 디비전 산출 (임계값 단일 출처)")
    class ToDivision {

        @ParameterizedTest(name = "{0}")
        @EnumSource(Tier.class)
        @DisplayName("모든 티어의 디비전이 고정된다")
        void division_isPinnedForEveryTier(Tier tier) {
            assertThat(tier.toDivision()).isEqualTo(expectedDivision(tier));
        }
    }
}
