package com.hiarc.hiarc.global.solvedac.exception;

import com.hiarc.hiarc.global.common.apiPayload.code.status.ErrorStatus;
import java.time.Duration;
import java.util.Objects;

/**
 * 요청 예산이 모자라 호출하지 못했다. solved.ac 가 {@code 429} 를 돌려준 경우와, 로컬 리미터가 기다릴 수 있는 시간 안에 예산을 내주지 못한 경우
 * 둘 다 이 예외다. 어느 쪽이든 호출자는 {@link #getRetryAfter()} 만큼 뒤에 다시 시도하면 된다.
 */
public final class SolvedAcRateLimitedException extends SolvedAcException {

    private final Duration retryAfter;

    public SolvedAcRateLimitedException(Duration retryAfter) {
        super(ErrorStatus.SOLVEDAC_RATE_LIMITED);
        Objects.requireNonNull(retryAfter, "retryAfter");
        this.retryAfter = retryAfter.isNegative() ? Duration.ZERO : retryAfter;
    }

    /** 다시 시도해도 되는 시점까지 남은 시간. 음수는 0 으로 맞춘다. */
    public Duration getRetryAfter() {
        return retryAfter;
    }
}
