package com.hiarc.hiarc.global.solvedac.exception;

import com.hiarc.hiarc.global.common.apiPayload.code.status.ErrorStatus;

/**
 * 오류 봉투가 붙은 {@code 404}. 그 핸들의 사용자가 없다는 뜻이며 대개 핸들 변경이 원인.
 * 봉투 없는 404 는 경로·프록시 문제라, 멀쩡한 회원이 핸들 변경으로 기록되지 않도록 {@link SolvedAcUnavailableException} 으로 처리
 */
public final class SolvedAcUserNotFoundException extends SolvedAcException {

    public SolvedAcUserNotFoundException() {
        super(ErrorStatus.SOLVEDAC_USER_NOT_FOUND);
    }
}
