package com.hiarc.hiarc.domain.rating.application.refresh;

import com.hiarc.hiarc.global.solvedac.SolvedAcCallPurpose;
import com.hiarc.hiarc.global.solvedac.support.SolvedAcRateLimiter;
import java.time.Instant;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/**
 * 호출 속도는 틱 간격이 아닌 리미터의 {@code batch-per-second} 가 결정. 요청 한도에 걸린 회원은 쓴 것이 없으므로 큐 맨 앞에 복귀.
 * 앱 자격 증명이 거부되면 회원마다 ERROR 가 남지 않도록 이번 주기의 큐를 비우고 다음 적재 주기에 재시도
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class RatingRefreshWorker {

    private final RatingRefreshQueue queue;
    private final MemberRatingRefresher refresher;
    private final SolvedAcRateLimiter rateLimiter;
    private final RatingRefreshCycleStats stats;

    @Scheduled(
            fixedDelayString = "${hiarc.rating.queue.worker-delay}",
            initialDelayString = "${hiarc.rating.queue.worker-delay}")
    public void work() {
        if (queue.isEmpty() || !rateLimiter.canAcquire(SolvedAcCallPurpose.BATCH)) {
            return;
        }
        Long memberV3Id = queue.poll();
        if (memberV3Id == null) {
            return;
        }
        RefreshResult result = refresher.refresh(memberV3Id);
        if (result.outcome() == RefreshResult.Outcome.RATE_LIMITED) {
            queue.enqueueFirst(memberV3Id);
        } else if (result.outcome() == RefreshResult.Outcome.AUTH_FAILED) {
            int dropped = queue.clear();
            log.warn("rating-worker-stopped reason=solvedac-auth dropped={} — 다음 적재 주기에 다시 시도한다", dropped);
        }
        stats.record(result, Instant.now());
    }
}
