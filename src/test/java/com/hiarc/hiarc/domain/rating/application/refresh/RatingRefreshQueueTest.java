package com.hiarc.hiarc.domain.rating.application.refresh;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class RatingRefreshQueueTest {

    private final RatingRefreshQueue queue = new RatingRefreshQueue();

    @Test
    @DisplayName("넣은 순서대로 꺼낸다")
    void fifo() {
        queue.enqueue(1L);
        queue.enqueue(2L);
        queue.enqueue(3L);

        assertThat(queue.poll()).isEqualTo(1L);
        assertThat(queue.poll()).isEqualTo(2L);
        assertThat(queue.poll()).isEqualTo(3L);
        assertThat(queue.poll()).isNull();
        assertThat(queue.isEmpty()).isTrue();
    }

    @Test
    @DisplayName("이미 기다리는 회원은 다시 넣지 않고 자리도 바꾸지 않는다")
    void enqueueIgnoresWaitingMember() {
        assertThat(queue.enqueue(1L)).isTrue();
        queue.enqueue(2L);

        assertThat(queue.enqueue(1L)).isFalse();

        assertThat(queue.size()).isEqualTo(2);
        assertThat(queue.poll()).isEqualTo(1L);
    }

    @Test
    @DisplayName("enqueueFirst 는 새 회원을 맨 앞에 넣는다")
    void enqueueFirstNewMember() {
        queue.enqueue(1L);
        queue.enqueue(2L);

        queue.enqueueFirst(3L);

        assertThat(queue.poll()).isEqualTo(3L);
        assertThat(queue.poll()).isEqualTo(1L);
    }

    @Test
    @DisplayName("enqueueFirst 는 이미 기다리는 회원을 맨 앞으로 옮기고 두 번 넣지 않는다")
    void enqueueFirstMovesWaitingMember() {
        queue.enqueue(1L);
        queue.enqueue(2L);
        queue.enqueue(3L);

        queue.enqueueFirst(3L);

        assertThat(queue.size()).isEqualTo(3);
        assertThat(queue.poll()).isEqualTo(3L);
        assertThat(queue.poll()).isEqualTo(1L);
        assertThat(queue.poll()).isEqualTo(2L);
        assertThat(queue.poll()).isNull();
    }

    @Test
    @DisplayName("꺼낸 회원은 다시 넣을 수 있다")
    void pollReleasesMember() {
        queue.enqueue(1L);
        queue.poll();

        assertThat(queue.enqueue(1L)).isTrue();
        assertThat(queue.size()).isEqualTo(1);
    }

    @Test
    @DisplayName("clear 는 기다리는 회원을 모두 빼고 뺀 수를 돌려준다")
    void clearDropsEveryone() {
        queue.enqueue(1L);
        queue.enqueue(2L);

        assertThat(queue.clear()).isEqualTo(2);
        assertThat(queue.isEmpty()).isTrue();
        assertThat(queue.enqueue(1L)).isTrue();
    }
}
