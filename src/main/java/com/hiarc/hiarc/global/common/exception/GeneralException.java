package com.hiarc.hiarc.global.common.exception;

import com.hiarc.hiarc.global.common.apiPayload.code.BaseErrorCode;
import com.hiarc.hiarc.global.common.apiPayload.code.dto.ErrorReasonDTO;
import lombok.Getter;
import lombok.extern.slf4j.Slf4j;

@Slf4j
@Getter
public class GeneralException extends RuntimeException {

    private final BaseErrorCode code;

    public GeneralException(BaseErrorCode code) {
        super(code.getReason().message());
        this.code = code;
        log.warn(
                "GeneralException 생성: code={}, message={}",
                code.getReason().code(),
                code.getReason().message());
    }

    public ErrorReasonDTO getErrorReason() {
        return this.code.getReason();
    }

    public ErrorReasonDTO getErrorReasonHttpStatus() {
        return this.code.getReasonHttpStatus();
    }
}
