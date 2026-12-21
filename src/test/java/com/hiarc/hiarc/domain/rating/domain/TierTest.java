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

/**
 * {@link Tier} 단위 테스트.
 *
 * <p>티어 enum 은 원래 두 벌이었다 — {@code domain/rating/domain/Tier} 와 {@code global/enums/TierCategory} 가 31개
 * 상수·라벨·{@code tierRating} 까지 똑같고 정적 헬퍼만 달랐다. {@code Tier} 를 채택하고 {@code TierCategory} 를 삭제했으므로(부록 A
 * D6), <b>삭제된 {@code TierCategoryTest} 가 검증하던 케이스를 여기로 이관</b>했다.
 *
 * <p>이관 대상이던 {@code TierCategory.fromLeveltoTierRating(level)} 은 {@code Tier.getTier(level).getTierRating()}
 * 으로 대체된다.
 */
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
            // getLevel().equals(null) 은 false 를 반환할 뿐 터지지 않는다 —
            // 순회가 끝나고 정상적으로 도메인 예외가 나간다.
            assertThatThrownBy(() -> Tier.getTier(null))
                    .isInstanceOf(GeneralException.class)
                    .extracting(e -> ((GeneralException) e).getCode())
                    .isEqualTo(ErrorStatus.TIER_LEVEL_INVALID);
        }
    }

    /**
     * 삭제된 {@code TierCategoryTest} 에서 이관한 케이스.
     *
     * <p>{@code TierCategory.fromLeveltoTierRating(level)} 이 검증하던 경계값 셋(최소·중간·최대) 가운데 최대만 여기 남겼다.
     * 최소(레벨 0 → 1점)와 중간(GOLD_5, 배율 2 → 24점)은 {@code SolvedProblemScoringPolicyTest} 가 실제 점수 경로로 단언한다. 값은
     * 리터럴로 적는다 — getter 로 기대값을 만들면 상수가 바뀔 때 함께 바뀌어 아무것도 검증하지 못한다.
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

    /**
     * solved.ac Master(31).
     *
     * <p>solved.ac {@code GET /users/{handle}} 의 사용자 {@code tier} 는 0~31 이다. {@code MASTER} 를 더하기 전에는 31 을 받으면
     * {@code TIER_LEVEL_INVALID} 가 났다. 값은 리터럴로 적는다 — getter 로 기대값을 만들면 상수가 바뀔 때 함께 바뀐다.
     */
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
        @DisplayName("티어 라벨은 우리 표기(아라비아 숫자)를 쓴다 — LinearSolve 의 'Gold III' 를 쓰지 않는다")
        void usesOwnLabelNotation() {
            // 부록 A D7. LinearSolve 응답의 label 을 그대로 받아 쓰지 않겠다는 결정을 고정한다.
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
     * {@code UNRATED(0)} 존치 의도 (부록 A D6-1).
     *
     * <p>LinearSolve 의 {@code level} 은 <b>1–30</b> 이라 0 을 절대 보내지 않는다. 그럼에도 지우지 않는 이유는
     * <b>초기 상태</b>로 필요하기 때문이다 — 아직 한 번도 티어가 갱신되지 않은 회원이 여기에 놓인다.
     *
     * <p>이 클래스는 "미사용처럼 보이니 지워도 되겠다" 는 판단을 막기 위한 의도 기록이다. 신규 레이팅이 UNRATED 로 시작한다는
     * 존치 이유 자체는 {@code RatingV3Test.CreateFor.initialState} 가 고정한다.
     */
    @Nested
    @DisplayName("UNRATED(0) 존치 의도")
    class UnratedIsIntentionallyKept {

        @Test
        @DisplayName("UNRATED 는 레벨 0 이며 LinearSolve 범위(1~30) 밖이다")
        void unratedIsOutsideProviderRange() {
            assertThat(Tier.UNRATED.getLevel()).isZero();
            assertThat(Tier.values()).hasSize(32);
        }
    }

    /**
     * 티어 → 디비전 기대값 (현행 동작 고정).
     *
     * <p>프로덕션의 {@code >=} 비교를 그대로 옮겨 적으면 같은 실수를 함께 하게 되므로, <b>32개 상수를 하나씩 열거</b>한다. {@code default}
     * 절이 없어 티어가 추가되면 <b>컴파일이 깨진다</b> — 새 티어의 디비전을 누락한 채 통과하는 일이 없다.
     *
     * <p>32개 전수 고정은 {@link ToDivision} 이 맡고, {@code RatingV3Test} · {@code SeasonScoreV3Test} 는 대표 티어에서 같은 표를
     * 재사용한다.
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
     * {@code toDivision()} 자체에 대한 직접 검증.
     *
     * <p>디비전 판정의 단일 출처인 이 메서드를 직접 호출해 32개 티어를 고정한다. {@code RatingV3}·{@code SeasonScoreV3} 테스트는
     * 대표 티어만 확인하므로, 전수 고정은 여기서 맡는다. 기대값 표는 {@link #expectedDivision(Tier)} 다.
     */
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
