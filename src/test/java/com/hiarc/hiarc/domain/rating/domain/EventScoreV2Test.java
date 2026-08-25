package com.hiarc.hiarc.domain.rating.domain;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

/**
 * {@link EventScoreV2} 엔티티 단위 테스트.
 *
 * <p>핵심은 {@link EventScoreV2#updateRanking(Integer)} 의 <b>존재</b> 자체다. 구 {@link EventScore} 는 같은 필드를 갖고도
 * 이를 채우는 경로가 없어 컬럼이 영구히 {@code null} 이었다.
 */
class EventScoreV2Test {

    @Nested
    @DisplayName("createFor")
    class CreateFor {

        @Test
        @DisplayName("점수 0 · 랭킹 null 로 시작한다")
        void initialState() {
            EventScoreV2 score = EventScoreV2.createFor(null, null);

            assertThat(score.getScore()).isZero();
            assertThat(score.getRanking()).isNull();
        }
    }

    @Nested
    @DisplayName("increaseScore")
    class IncreaseScore {

        @Test
        @DisplayName("점수가 누적된다")
        void accumulatesScore() {
            EventScoreV2 score = EventScoreV2.createFor(null, null);

            score.increaseScore(5);
            score.increaseScore(2);

            assertThat(score.getScore()).isEqualTo(7);
        }
    }

    @Nested
    @DisplayName("updateRanking")
    class UpdateRanking {

        @Test
        @DisplayName("랭킹을 설정한다 — 구 EventScore 에 없던 쓰기 경로다")
        void setsRanking() {
            EventScoreV2 score = EventScoreV2.createFor(null, null);

            score.updateRanking(3);

            assertThat(score.getRanking()).isEqualTo(3);
        }

        @Test
        @DisplayName("다시 계산한 랭킹으로 덮어쓸 수 있다")
        void overwritesRanking() {
            EventScoreV2 score = EventScoreV2.createFor(null, null);
            score.updateRanking(3);

            score.updateRanking(1);

            assertThat(score.getRanking()).isEqualTo(1);
        }
    }
}
