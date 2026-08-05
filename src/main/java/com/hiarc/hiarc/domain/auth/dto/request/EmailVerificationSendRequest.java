package com.hiarc.hiarc.domain.auth.dto.request;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;

/** 인증 코드 발송 요청. 허용 도메인 여부는 형식 검증이 아니라 {@code HongikEmailPolicy} 가 판정한다. */
public record EmailVerificationSendRequest(
        @NotBlank(message = "이메일은 필수 항목입니다.") @Email(message = "이메일 형식이 올바르지 않습니다.")
        String email) {}
