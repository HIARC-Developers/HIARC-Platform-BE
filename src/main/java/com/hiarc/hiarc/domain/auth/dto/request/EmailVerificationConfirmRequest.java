package com.hiarc.hiarc.domain.auth.dto.request;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;

/** 인증 코드 검증 요청. 코드를 발급받은 주소와 같은 주소여야 통과한다. */
public record EmailVerificationConfirmRequest(
        @NotBlank(message = "이메일은 필수 항목입니다.") @Email(message = "이메일 형식이 올바르지 않습니다.")
        String email,

        @NotBlank(message = "인증 코드는 필수 항목입니다.") @Pattern(regexp = "^\\d{6}$", message = "인증 코드는 6자리 숫자입니다.")
        String code) {}
