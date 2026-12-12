package com.hiarc.hiarc.global.solvedac.exception;

import com.hiarc.hiarc.global.common.apiPayload.code.status.ErrorStatus;
import com.hiarc.hiarc.global.common.exception.GeneralException;

/**
 * solved.ac 호출 실패의 공통 부모.
 *
 * <p>이 저장소의 예외는 {@link GeneralException} 하나로 통일되어 있지만 solved.ac 호출은 예외로 둔다. 레이팅 큐 워커가 실패 종류마다 다르게
 * 움직여야 하고(429 는 회원을 큐 맨 앞에 되돌림, 404 는 핸들 변경 기록, 장애는 다음 주기에 재처리), 429 는 {@code retryAfter} 를 실어 날라야
 * 하기 때문이다. 웹 요청에서 올라오면 {@code GeneralException} 이므로 {@code GlobalExceptionHandler} 가 그대로 응답으로 옮긴다.
 *
 * <p>봉인해 두어 호출자가 {@code switch} 로 네 종류를 빠짐없이 다룰 수 있게 한다.
 */
public abstract sealed class SolvedAcException extends GeneralException
        permits SolvedAcUserNotFoundException,
                SolvedAcRateLimitedException,
                SolvedAcAuthException,
                SolvedAcUnavailableException {

    protected SolvedAcException(ErrorStatus status) {
        super(status);
    }
}
