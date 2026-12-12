package com.hiarc.hiarc.domain.rating.application.refresh;

import com.hiarc.hiarc.global.solvedac.SolvedAcCallPurpose;
import com.hiarc.hiarc.global.solvedac.support.SolvedAcRateLimiter;
import java.time.Instant;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/**
 * 레이팅 갱신 큐에서 회원을 한 명씩 꺼내 갱신한다.
 *
 * <p>틱마다 리미터가 배치 호출을 허락할 때만 꺼낸다. 실제 호출 속도는 틱 간격이 아니라 리미터의 {@code batch-per-second} 가 정한다. 꺼낸 뒤에
 * 요청 한도에 걸리면 아무것도 쓰지 않았으므로 큐 맨 앞에 되돌린다.
 *
 * <p>solved.ac 가 앱 자격 증명을 거부하면 남은 회원도 모두 같은 이유로 실패한다. 회원마다 ERROR 를 남기지 않도록 이번 주기의 큐를 비우고 멈춘다. 다음
 * 적재 주기가 다시 채우므로 자격 증명을 고치면 저절로 이어진다.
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
