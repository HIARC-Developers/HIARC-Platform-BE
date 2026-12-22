package com.hiarc.hiarc.global.solvedac.exception;

import com.hiarc.hiarc.global.common.apiPayload.code.status.ErrorStatus;

/** {@code 401}·{@code 403}. 클라이언트 자격 증명이나 scope 문제라 설정을 고치기 전에는 재시도해도 같은 결과 */
public final class SolvedAcAuthException extends SolvedAcException {

    public SolvedAcAuthException() {
        super(ErrorStatus.SOLVEDAC_AUTH_FAILED);
    }
}
