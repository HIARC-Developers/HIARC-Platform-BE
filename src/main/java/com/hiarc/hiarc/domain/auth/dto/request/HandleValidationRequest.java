package com.hiarc.hiarc.domain.auth.dto.request;

import jakarta.validation.constraints.NotBlank;

/** auth 외 study·award·member 관리자 API 3개 모듈이 공유하는 DTO — auth 의 핸들 검증 엔드포인트가 사라진 뒤에도 존치한다. */
public record HandleValidationRequest(@NotBlank String handle) {}
