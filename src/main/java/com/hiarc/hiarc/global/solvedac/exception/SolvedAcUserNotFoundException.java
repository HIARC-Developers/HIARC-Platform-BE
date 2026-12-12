package com.hiarc.hiarc.global.solvedac.exception;

import com.hiarc.hiarc.global.common.apiPayload.code.status.ErrorStatus;

/**
 * {@code 404} — 그 핸들의 사용자가 solved.ac 에 없다. 대개 핸들을 바꾼 경우다.
 *
 * <p>solved.ac 오류 봉투가 붙은 404 만 이 예외가 된다. 봉투가 없는 404 는 경로·프록시 문제라 {@link SolvedAcUnavailableException}
 * 으로 간다 — 그걸 "사용자 없음" 으로 받으면 멀쩡한 회원의 핸들이 바뀐 것으로 기록된다.
 */
public final class SolvedAcUserNotFoundException extends SolvedAcException {

    public SolvedAcUserNotFoundException() {
        super(ErrorStatus.SOLVEDAC_USER_NOT_FOUND);
    }
}
