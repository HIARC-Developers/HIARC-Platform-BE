package com.hiarc.hiarc.domain.rating.application.refresh;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.hiarc.hiarc.domain.rating.application.refresh.RefreshResult.Outcome;
import com.hiarc.hiarc.global.solvedac.SolvedAcCallPurpose;
import com.hiarc.hiarc.global.solvedac.support.SolvedAcRateLimiter;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class RatingRefreshWorkerTest {

    private final RatingRefreshQueue queue = new RatingRefreshQueue();
    private final MemberRatingRefresher refresher = mock(MemberRatingRefresher.class);
    private final SolvedAcRateLimiter rateLimiter = mock(SolvedAcRateLimiter.class);
    private final RatingRefreshCycleStats stats = new RatingRefreshCycleStats();
    private final RatingRefreshWorker worker = new RatingRefreshWorker(queue, refresher, rateLimiter, stats);

    @Test
    @DisplayName("큐가 비었으면 아무것도 하지 않는다")
    void emptyQueue() {
        when(rateLimiter.canAcquire(SolvedAcCallPurpose.BATCH)).thenReturn(true);

        worker.work();

        verify(refresher, never()).refresh(anyLong());
    }

    @Test
    @DisplayName("리미터가 배치를 허락하지 않으면 꺼내지 않는다")
    void limiterRefuses() {
        queue.enqueue(1L);
        when(rateLimiter.canAcquire(SolvedAcCallPurpose.BATCH)).thenReturn(false);

        worker.work();

        verify(refresher, never()).refresh(anyLong());
        assertThat(queue.size()).isEqualTo(1);
    }

    @Test
    @DisplayName("한 틱에 한 명만 꺼내 갱신한다")
    void refreshesOneMember() {
        queue.enqueue(1L);
        queue.enqueue(2L);
        when(rateLimiter.canAcquire(SolvedAcCallPurpose.BATCH)).thenReturn(true);
        when(refresher.refresh(1L)).thenReturn(RefreshResult.of(Outcome.UPDATED, 1, 2));

        worker.work();

        verify(refresher).refresh(1L);
        verify(refresher, never()).refresh(2L);
        assertThat(queue.poll()).isEqualTo(2L);
    }

    @Test
    @DisplayName("요청 한도에 걸린 회원은 큐 맨 앞에 되돌린다")
    void requeuesRateLimitedMemberFirst() {
        queue.enqueue(1L);
        queue.enqueue(2L);
        when(rateLimiter.canAcquire(SolvedAcCallPurpose.BATCH)).thenReturn(true);
        when(refresher.refresh(1L)).thenReturn(RefreshResult.of(Outcome.RATE_LIMITED, 0, 0));

        worker.work();

        assertThat(queue.poll()).isEqualTo(1L);
        assertThat(queue.poll()).isEqualTo(2L);
    }

    @Test
    @DisplayName("장애로 실패한 회원은 되돌리지 않는다. 다음 주기에 다시 들어온다")
    void doesNotRequeueFailedMember() {
        queue.enqueue(1L);
        when(rateLimiter.canAcquire(SolvedAcCallPurpose.BATCH)).thenReturn(true);
        when(refresher.refresh(1L)).thenReturn(RefreshResult.of(Outcome.FAILED, 0, 1));

        worker.work();

        assertThat(queue.isEmpty()).isTrue();
    }

    @Test
    @DisplayName("자격 증명이 거부되면 이번 주기의 큐를 비운다")
    void clearsQueueWhenAuthFails() {
        queue.enqueue(1L);
        queue.enqueue(2L);
        queue.enqueue(3L);
        when(rateLimiter.canAcquire(SolvedAcCallPurpose.BATCH)).thenReturn(true);
        when(refresher.refresh(1L)).thenReturn(RefreshResult.of(Outcome.AUTH_FAILED, 0, 1));

        worker.work();
        worker.work();

        assertThat(queue.isEmpty()).isTrue();
        verify(refresher, never()).refresh(2L);
    }
}
