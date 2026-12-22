package com.hiarc.hiarc.global.solvedac.exception;

import com.hiarc.hiarc.global.common.apiPayload.code.status.ErrorStatus;
import com.hiarc.hiarc.global.common.exception.GeneralException;

/**
 * 실패 종류마다 레이팅 큐 워커의 동작이 다르고 429 는 {@code retryAfter} 가 필요해, {@link GeneralException} 단일 예외 원칙에서 제외.
 * 봉인은 호출자가 {@code switch} 로 네 종류를 빠짐없이 다룰 수 있게 하려는 용도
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
