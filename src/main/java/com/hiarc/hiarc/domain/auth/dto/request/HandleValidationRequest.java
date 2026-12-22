package com.hiarc.hiarc.domain.auth.dto.request;

import jakarta.validation.constraints.NotBlank;

/** auth 에서는 쓰지 않지만 study·award·member 관리자 API 가 공유하는 DTO 라 존치 */
public record HandleValidationRequest(@NotBlank String handle) {}
