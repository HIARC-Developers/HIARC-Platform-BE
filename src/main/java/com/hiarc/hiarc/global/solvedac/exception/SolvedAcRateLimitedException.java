package com.hiarc.hiarc.global.solvedac.exception;

import com.hiarc.hiarc.global.common.apiPayload.code.status.ErrorStatus;
import java.time.Duration;
import java.util.Objects;

/**
 * solved.ac 의 {@code 429}, 또는 로컬 리미터가 기다릴 수 있는 시간 안에 예산을 내주지 못한 경우.
 * 어느 쪽이든 {@link #getRetryAfter()} 뒤에 재시도 가능
 */
public final class SolvedAcRateLimitedException extends SolvedAcException {

    private final Duration retryAfter;

    public SolvedAcRateLimitedException(Duration retryAfter) {
        super(ErrorStatus.SOLVEDAC_RATE_LIMITED);
        Objects.requireNonNull(retryAfter, "retryAfter");
        this.retryAfter = retryAfter.isNegative() ? Duration.ZERO : retryAfter;
    }

    /** 다시 시도해도 되는 시점까지 남은 시간. 음수는 0 으로 보정 */
    public Duration getRetryAfter() {
        return retryAfter;
    }
}
