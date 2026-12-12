package com.hiarc.hiarc.domain.rating.application.refresh;

import static org.assertj.core.api.Assertions.assertThat;

import com.hiarc.hiarc.domain.rating.application.refresh.RefreshResult.Outcome;
import java.time.Instant;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class RatingRefreshCycleStatsTest {

    private final RatingRefreshCycleStats stats = new RatingRefreshCycleStats();
    private final Instant start = Instant.parse("2026-12-12T00:00:00Z");

    @Test
    @DisplayName("첫 주기 전에는 남길 주기가 없다")
    void noCycleBeforeFirstEnqueue() {
        assertThat(stats.hasCycle()).isFalse();
    }

    @Test
    @DisplayName("회원별 결과를 모아 지표 한 줄로 만든다")
    void summarizesCycle() {
        stats.startCycle(start, 5, 1);
        stats.record(RefreshResult.of(Outcome.UNCHANGED, 0, 1), start.plusSeconds(10));
        stats.record(RefreshResult.of(Outcome.UPDATED, 2, 3), start.plusSeconds(20));
        stats.record(RefreshResult.of(Outcome.HANDLE_EXPIRED, 0, 1), start.plusSeconds(30));
        stats.record(RefreshResult.of(Outcome.FAILED, 1, 2), start.plusSeconds(40));
        stats.record(RefreshResult.of(Outcome.RATE_LIMITED, 1, 2), start.plusSeconds(90));

        assertThat(stats.summarize(1))
                .isEqualTo("rating-cycle enqueued=5 skippedStale=1 processed=3 unchanged=1 feedPages=4 unitsUsed=9"
                        + " leftover=1 rateLimited=1 failed=1 durationSec=40");
    }

    @Test
    @DisplayName("새 주기를 시작하면 직전 주기 값을 비운다")
    void startCycleResets() {
        stats.startCycle(start, 5, 1);
        stats.record(RefreshResult.of(Outcome.UPDATED, 2, 3), start.plusSeconds(20));

        stats.startCycle(start.plusSeconds(900), 2, 0);

        assertThat(stats.summarize(0))
                .isEqualTo("rating-cycle enqueued=2 skippedStale=0 processed=0 unchanged=0 feedPages=0 unitsUsed=0"
                        + " leftover=0 rateLimited=0 failed=0 durationSec=0");
    }
}
