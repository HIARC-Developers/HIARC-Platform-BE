package com.hiarc.Hiting.global.common.exception;

import com.hiarc.Hiting.global.common.apiPayload.code.BaseErrorCode;

public class SolvedAcException extends RuntimeException {
    private final BaseErrorCode code;
    private final String handle;

    public SolvedAcException(BaseErrorCode code) {
        this(code, null);
    }

    public SolvedAcException(BaseErrorCode code, String handle) {
        super(code.getReason().getMessage());
        this.code = code;
        this.handle = handle;
    }

    public String getHandle() {
        return handle;
    }
}

