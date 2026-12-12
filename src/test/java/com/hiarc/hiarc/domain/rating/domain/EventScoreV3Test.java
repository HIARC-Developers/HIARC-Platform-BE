package com.hiarc.hiarc.domain.rating.domain;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/** {@link EventScoreV3} 엔티티 단위 테스트. */
class EventScoreV3Test {

    @Test
    @DisplayName("점수 0 · 랭킹 null 로 시작한다")
    void initialState() {
        EventScoreV3 score = EventScoreV3.createFor(null, null);

        assertThat(score.getScore()).isZero();
        assertThat(score.getRanking()).isNull();
    }

    @Test
    @DisplayName("점수가 누적되고 랭킹을 덮어쓸 수 있다")
    void scoreAndRanking() {
        EventScoreV3 score = EventScoreV3.createFor(null, null);

        score.increaseScore(5);
        score.increaseScore(7);
        score.updateRanking(1);

        assertThat(score.getScore()).isEqualTo(12);
        assertThat(score.getRanking()).isEqualTo(1);
    }
}
