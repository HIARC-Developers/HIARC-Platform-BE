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
        @EnumSource(Tier.class)
        @DisplayName("모든 티어가 자기 레벨로 조회된다")
        void everyTierIsLookedUpByItsLevel(Tier tier) {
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
     * <p>{@code TierCategory.fromLeveltoTierRating(level)} 이 검증하던 경계값 셋(최소·중간·최대)을 대체 표현으로 옮겼다. 값은
     * 리터럴로 적는다 — getter 로 기대값을 만들면 상수가 바뀔 때 함께 바뀌어 아무것도 검증하지 못한다.
     */
    @Nested
    @DisplayName("레벨 → 티어 레이팅 (구 TierCategory.fromLeveltoTierRating)")
    class LevelToTierRating {

        @Test
        @DisplayName("최소 레벨(0, Unrated)은 티어 레이팅 1")
        void unrated_returnsOne() {
            assertThat(Tier.getTier(0).getTierRating()).isEqualTo(1);
        }

        @Test
        @DisplayName("중간 레벨(11, Gold 5)은 티어 레이팅 12")
        void gold5_returnsTwelve() {
            assertThat(Tier.getTier(11).getTierRating()).isEqualTo(12);
        }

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

        @Test
        @DisplayName("MASTER 는 최상위 디비전(DIV_1)에 속한다")
        void masterBelongsToTopDivision() {
            assertThat(Tier.MASTER.toDivision()).isEqualTo(Division.DIV_1);
        }

        @Test
        @DisplayName("MASTER 의 티어 레이팅은 RUBY_1 과 같은 80 이다 — 점수는 문제 레벨로만 계산해 쓰이지 않는다")
        void masterTierRatingEqualsRuby1() {
            assertThat(Tier.MASTER.getTierRating()).isEqualTo(80);
        }
    }

    @Nested
    @DisplayName("속성 노출")
    class Attributes {

        @Test
        @DisplayName("레벨·티어명·티어 레이팅")
        void exposesAttributes() {
            assertThat(Tier.GOLD_5.getLevel()).isEqualTo(11);
            assertThat(Tier.GOLD_5.getTier()).isEqualTo("Gold 5");
            assertThat(Tier.GOLD_5.getTierRating()).isEqualTo(12);
        }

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
     * <p>이 테스트는 "미사용처럼 보이니 지워도 되겠다" 는 판단을 막기 위한 의도 기록이다.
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

        @Test
        @DisplayName("신규 레이팅의 초기 티어가 UNRATED 다 — 이것이 존치 이유다")
        void newRatingStartsAtUnrated() {
            Rating rating = Rating.createEmptyRating();

            assertThat(rating.getTier()).isEqualTo(Tier.UNRATED);
            assertThat(rating.getDivision()).isEqualTo(Division.DIV_3);
        }

        @Test
        @DisplayName("UNRATED 는 최하위 디비전(DIV_3)에 속한다")
        void unratedBelongsToLowestDivision() {
            assertThat(Tier.UNRATED.toDivision()).isEqualTo(Division.DIV_3);
        }
    }

    /**
     * {@code toDivision()} 자체에 대한 직접 검증.
     *
     * <p>{@link RatingTest} · {@link SeasonScoreTest} 는 호출부를 통해 간접 검증하므로, 여기서는 단일 출처가 된 이 메서드를 직접
     * 호출해 32개 티어를 고정한다. 기대값 표는 {@link RatingTest#expectedDivision(Tier)} 를 재사용한다.
     */
    @Nested
    @DisplayName("toDivision() 디비전 산출 (임계값 단일 출처)")
    class ToDivision {

        @ParameterizedTest(name = "{0}")
        @EnumSource(Tier.class)
        @DisplayName("모든 티어의 디비전이 고정된다")
        void division_isPinnedForEveryTier(Tier tier) {
            assertThat(tier.toDivision()).isEqualTo(RatingTest.expectedDivision(tier));
        }

        @Test
        @DisplayName("경계: SILVER_1→DIV_3, GOLD_5→DIV_2, GOLD_1→DIV_2, PLATINUM_5→DIV_1")
        void boundaries() {
            assertThat(Tier.SILVER_1.toDivision()).isEqualTo(Division.DIV_3);
            assertThat(Tier.GOLD_5.toDivision()).isEqualTo(Division.DIV_2);
            assertThat(Tier.GOLD_1.toDivision()).isEqualTo(Division.DIV_2);
            assertThat(Tier.PLATINUM_5.toDivision()).isEqualTo(Division.DIV_1);
        }
    }
}
