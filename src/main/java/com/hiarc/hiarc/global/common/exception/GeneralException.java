package com.hiarc.hiarc.global.common.exception;

import com.hiarc.hiarc.global.common.apiPayload.code.BaseErrorCode;
import com.hiarc.hiarc.global.common.apiPayload.code.dto.ErrorReasonDTO;
import lombok.Getter;

/**
 * 생성자에서 로깅 금지. 기록 여부와 레벨은 예외를 처리하는 {@link GlobalExceptionHandler} 의 책임.
 * 생성 시점에 찍으면 잡아서 정상 흐름으로 되돌린 예외까지 남고, 핸들러까지 올라간 예외는 두 번 기록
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
