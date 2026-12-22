package com.hiarc.hiarc.global.solvedac.exception;

import com.hiarc.hiarc.global.common.apiPayload.code.status.ErrorStatus;

/**
 * {@code 5xx}, 타임아웃, 본문 파싱 실패, 필수 필드 누락, 그 밖에 예상하지 못한 응답. 다음 주기에 재시도할 대상.
 * 빠진 필드를 0 이나 기본값으로 메우면 틀린 점수가 조용히 쌓이므로 이 예외로 노출
 */
public final class SolvedAcUnavailableException extends SolvedAcException {

    public SolvedAcUnavailableException() {
        super(ErrorStatus.SOLVEDAC_UNAVAILABLE);
    }

    /** 어느 단계에서 끊겼는지 스택트레이스로 알 수 있도록 원인 예외(타임아웃 등) 보존 */
    public SolvedAcUnavailableException(Throwable cause) {
        this();
        initCause(cause);
    }
}
