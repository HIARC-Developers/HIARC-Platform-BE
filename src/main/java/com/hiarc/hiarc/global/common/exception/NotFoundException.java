package com.hiarc.hiarc.global.common.exception;

import com.hiarc.hiarc.global.common.apiPayload.code.BaseErrorCode;
import lombok.Getter;

@Getter
public class NotFoundException extends RuntimeException {

    private final BaseErrorCode code;

    public NotFoundException(BaseErrorCode code) {
        super(code.getReason().getMessage());
        this.code = code;
    }
}
