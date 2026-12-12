package com.hiarc.hiarc.global.solvedac.exception;

import com.hiarc.hiarc.global.common.apiPayload.code.status.ErrorStatus;

/**
 * {@code 5xx}, 타임아웃, 본문 파싱 실패, 필수 필드 누락, 그 밖에 예상하지 못한 응답. 다음 주기에 다시 시도할 대상이다.
 *
 * <p>필수 필드가 빠진 응답을 0 이나 기본값으로 메우지 않고 이 예외로 드러낸다. 조용히 틀린 점수가 쌓이는 것보다 실패가 보이는 편이 낫다.
 */
public final class SolvedAcUnavailableException extends SolvedAcException {

    public SolvedAcUnavailableException() {
        super(ErrorStatus.SOLVEDAC_UNAVAILABLE);
    }

    /** 원인 예외(타임아웃 등)를 함께 남긴다. 스택트레이스가 있어야 어느 단계에서 끊겼는지 안다. */
    public SolvedAcUnavailableException(Throwable cause) {
        this();
        initCause(cause);
    }
}
