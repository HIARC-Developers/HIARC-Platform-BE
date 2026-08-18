package com.hiarc.hiarc.global.common.exception;

import com.hiarc.hiarc.global.common.apiPayload.code.BaseErrorCode;
import com.hiarc.hiarc.global.common.apiPayload.code.dto.ErrorReasonDTO;
import lombok.Getter;

/**
 * 비즈니스 예외.
 *
 * <p><b>생성자에서 로깅하지 않는다.</b> 예외를 기록할지, 어떤 레벨로 기록할지는 그 예외를 처리하는 쪽 —
 * {@link GlobalExceptionHandler} 의 책임이다. 생성 시점에 찍으면 잡아서 정상 흐름으로 되돌린 예외까지 로그에 남고,
 * 핸들러까지 올라간 예외는 같은 사건이 두 번 기록된다.
 */
@Getter
public class GeneralException extends RuntimeException {

    private final BaseErrorCode code;

    public GeneralException(BaseErrorCode code) {
        super(code.getReason().message());
        this.code = code;
    }

    public ErrorReasonDTO getErrorReason() {
        return this.code.getReason();
    }

    public ErrorReasonDTO getErrorReasonHttpStatus() {
        return this.code.getReasonHttpStatus();
    }
}
