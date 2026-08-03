package com.hiarc.hiarc.domain.auth.dto.response;

import com.hiarc.hiarc.domain.auth.dto.request.SignupDraftRequest;

/**
 * 저장해 둔 가입 폼 조회 결과.
 *
 * @param exists draft 존재 여부. false 면 {@code draft} 는 null 이다
 * @param draft 마지막으로 저장된 폼 스냅샷
 */
public record SignupDraftResponse(boolean exists, SignupDraftRequest draft) {

    public static SignupDraftResponse empty() {
        return new SignupDraftResponse(false, null);
    }

    public static SignupDraftResponse of(SignupDraftRequest draft) {
        return new SignupDraftResponse(true, draft);
    }
}
