package com.hiarc.hiarc.domain.rating.application.refresh;

import java.time.Duration;
import java.time.Instant;
import org.springframework.stereotype.Component;

/** 적재 주기 하나의 지표. 워커와 적재 스케줄러가 다른 스레드에서 쓰므로 모든 연산을 이 객체로 동기화 */
@Component
public class RatingRefreshCycleStats {

    private Instant startedAt;
    private Instant lastFinishedAt;
    private int enqueued;
    private int skippedStale;
    private int processed;
    private int unchanged;
    private int feedPages;
    private int unitsUsed;
    private int rateLimited;
    private int failed;

    public synchronized void startCycle(Instant now, int enqueued, int skippedStale) {
        this.startedAt = now;
        this.lastFinishedAt = null;
        this.enqueued = enqueued;
        this.skippedStale = skippedStale;
        this.processed = 0;
        this.unchanged = 0;
        this.feedPages = 0;
        this.unitsUsed = 0;
        this.rateLimited = 0;
        this.failed = 0;
    }

    public synchronized void record(RefreshResult result, Instant now) {
        feedPages += result.feedPages();
        unitsUsed += result.unitsUsed();
        switch (result.outcome()) {
            case RATE_LIMITED -> rateLimited++;
            case FAILED, AUTH_FAILED -> failed++;
            case UNCHANGED -> {
                unchanged++;
                processed++;
            }
            case UPDATED, HANDLE_EXPIRED, SKIPPED -> processed++;
        }
        if (result.outcome() != RefreshResult.Outcome.RATE_LIMITED) {
            lastFinishedAt = now;
        }
    }

    /** 재시작 직후 첫 적재에는 남길 직전 주기가 없어 {@code false} */
    public synchronized boolean hasCycle() {
        return startedAt != null;
    }

    /** @param leftover 다음 적재 직전에 큐에 남은 인원. 0보다 크면 한 주기가 제시간에 끝나지 않은 상태 */
    public synchronized String summarize(int leftover) {
        long durationSec = lastFinishedAt == null
                ? 0
                : Duration.between(startedAt, lastFinishedAt).toSeconds();
        return "rating-cycle enqueued=%d skippedStale=%d processed=%d unchanged=%d feedPages=%d unitsUsed=%d leftover=%d rateLimited=%d failed=%d durationSec=%d"
                .formatted(
                        enqueued,
                        skippedStale,
                        processed,
                        unchanged,
                        feedPages,
                        unitsUsed,
                        leftover,
                        rateLimited,
                        failed,
                        durationSec);
    }
}
