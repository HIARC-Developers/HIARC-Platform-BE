package com.hiarc.hiarc.domain.auth.dto.response;

import com.hiarc.hiarc.domain.auth.dto.request.SignupDraftRequest;

/** @param exists false 면 {@code draft} 는 null */
public record SignupDraftResponse(boolean exists, SignupDraftRequest draft) {

    public static SignupDraftResponse empty() {
        return new SignupDraftResponse(false, null);
    }

    public static SignupDraftResponse of(SignupDraftRequest draft) {
        return new SignupDraftResponse(true, draft);
    }
}
