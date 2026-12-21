package com.hiarc.hiarc.domain.rating.domain;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

/**
 * {@link SeasonScoreV2} 엔티티 단위 테스트.
 *
 * <p>연관({@code season} / {@code semesterMember})은 {@code null} 로 둔다. 이 테스트가 고정하려는 것은 시즌 시작 시점
 * 디비전 스냅샷이 한 번만 정해진다는 상태 전이뿐이다.
 */
class SeasonScoreV2Test {

    @Nested
    @DisplayName("updateDivision")
    class UpdateDivision {

        @Test
        @DisplayName("두 번째 호출은 무시된다 — 시즌 시작 시점 스냅샷은 엔티티가 직접 지킨다")
        void ignoresSecondCall() {
            SeasonScoreV2 score = SeasonScoreV2.createFor(null, null);
            score.updateDivision(Tier.RUBY_1);

            score.updateDivision(Tier.BRONZE_5);

            assertThat(score.getDivision())
                    .as("한 번 확정된 디비전이 새 호출자에 의해 조용히 바뀌면 '디비전은 시즌 중 불변' 이 깨진다")
                    .isEqualTo(Division.DIV_1);
        }
    }
}
