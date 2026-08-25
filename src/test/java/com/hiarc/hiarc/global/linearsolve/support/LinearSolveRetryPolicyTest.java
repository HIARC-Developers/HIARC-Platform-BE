package com.hiarc.hiarc.global.linearsolve.support;

import static org.assertj.core.api.Assertions.assertThat;

import com.hiarc.hiarc.global.common.apiPayload.code.status.ErrorStatus;
import com.hiarc.hiarc.global.common.exception.GeneralException;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;

/** {@link LinearSolveRetryPolicy} 단위 테스트. */
class LinearSolveRetryPolicyTest {

    @ParameterizedTest
    @EnumSource(
            value = ErrorStatus.class,
            names = {"LINEARSOLVE_RATE_LIMITED", "LINEARSOLVE_API_ERROR", "LINEARSOLVE_UNAUTHORIZED"})
    @DisplayName("시간이 지나면 해소될 수 있는 오류는 재시도한다")
    void transientErrorsAreRetryable(ErrorStatus status) {
        assertThat(LinearSolveRetryPolicy.isRetryable(new GeneralException(status)))
                .isTrue();
    }

    @ParameterizedTest
    @EnumSource(
            value = ErrorStatus.class,
            names = {
                "LINEARSOLVE_RESPONSE_SCHEMA_MISMATCH",
                "LINEARSOLVE_FORBIDDEN",
                "LINEARSOLVE_NOT_FOUND",
                "LINEARSOLVE_TOO_MANY_HANDLES",
                "LINEARSOLVE_INVALID_RANGE",
                "LINEARSOLVE_INVALID_REQUEST",
                "LINEARSOLVE_CONFLICT",
                "LINEARSOLVE_ENDPOINT_UNAVAILABLE"
            })
    @DisplayName("우리가 고치거나 상대가 바뀌어야 하는 오류는 재시도하지 않는다")
    void permanentErrorsAreNotRetryable(ErrorStatus status) {
        assertThat(LinearSolveRetryPolicy.isRetryable(new GeneralException(status)))
                .isFalse();
    }

    @Test
    @DisplayName("LinearSolve 와 무관한 GeneralException 은 재시도한다")
    void unrelatedGeneralExceptionIsRetryable() {
        assertThat(LinearSolveRetryPolicy.isRetryable(new GeneralException(ErrorStatus.MEMBER_NOT_FOUND)))
                .isTrue();
    }

    @Test
    @DisplayName("모르는 예외는 재시도한다 — 잘못 포기하면 동기화가 조용히 빠진다")
    void unknownExceptionIsRetryable() {
        assertThat(LinearSolveRetryPolicy.isRetryable(new IllegalStateException("boom")))
                .isTrue();
    }
}
