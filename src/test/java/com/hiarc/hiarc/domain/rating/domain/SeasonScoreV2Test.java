package com.hiarc.hiarc.domain.rating.domain;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;

/**
 * {@link SeasonScoreV2} 엔티티 단위 테스트.
 *
 * <p>디비전 기대표는 {@link RatingTest#expectedDivision(Tier)} 를 재사용한다 — 구 {@link SeasonScore} 와 <b>같은 표</b>에
 * 묶여야 v2 전환이 디비전 판정을 바꾸지 않았다는 증거가 된다.
 *
 * <p>연관({@code season} / {@code semesterMember})은 {@code null} 로 둔다. 이 테스트가 고정하려는 것은 순수 상태 전이이고, 연관
 * 매핑은 {@code @DataJpaTest}(M0-3)가 검증한다.
 */
class SeasonScoreV2Test {

    @Nested
    @DisplayName("createFor")
    class CreateFor {

        @Test
        @DisplayName("점수 0 · 랭킹 null · 디비전 null 로 시작한다")
        void initialState() {
            SeasonScoreV2 score = SeasonScoreV2.createFor(null, null);

            assertThat(score.getScore()).isZero();
            assertThat(score.getRanking()).isNull();
            assertThat(score.getDivision())
                    .as("디비전은 시즌 시작 시점 스냅샷이라 생성 시점에는 아직 정해지지 않는다")
                    .isNull();
        }
    }

    @Nested
    @DisplayName("updateDivision")
    class UpdateDivision {

        @ParameterizedTest(name = "{0}")
        @EnumSource(Tier.class)
        @DisplayName("모든 티어에서 구 SeasonScore 와 같은 디비전을 낸다")
        void sameDivisionAsLegacy(Tier tier) {
            SeasonScoreV2 score = SeasonScoreV2.createFor(null, null);

            score.updateDivision(tier);

            assertThat(score.getDivision()).isEqualTo(RatingTest.expectedDivision(tier));
        }

        @Test
        @DisplayName("두 번째 호출이 값을 덮어쓴다 — 1회 호출은 호출자의 책임이다")
        void isNotGuardedAgainstSecondCall() {
            SeasonScoreV2 score = SeasonScoreV2.createFor(null, null);
            score.updateDivision(Tier.RUBY_1);

            score.updateDivision(Tier.BRONZE_5);

            assertThat(score.getDivision())
                    .as("관리자 일괄 생성이 티어 관측보다 먼저 일어날 수 있어 '먼저 넣은 값이 옳다' 고 단정할 수 없다. 구 코드도 일괄 생성 직후 첫 관측이 덮어썼다")
                    .isEqualTo(Division.DIV_3);
        }
    }

    @Nested
    @DisplayName("increaseScore · updateRanking")
    class Mutators {

        @Test
        @DisplayName("점수가 누적된다")
        void accumulatesScore() {
            SeasonScoreV2 score = SeasonScoreV2.createFor(null, null);

            score.increaseScore(3);
            score.increaseScore(4);

            assertThat(score.getScore()).isEqualTo(7);
        }

        @Test
        @DisplayName("랭킹을 설정한다")
        void setsRanking() {
            SeasonScoreV2 score = SeasonScoreV2.createFor(null, null);

            score.updateRanking(1);

            assertThat(score.getRanking()).isEqualTo(1);
        }
    }
}
