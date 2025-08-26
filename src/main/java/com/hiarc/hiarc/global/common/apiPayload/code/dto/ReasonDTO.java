package com.hiarc.hiarc.global.common.apiPayload.code.dto;

import org.springframework.http.HttpStatus;

public record ReasonDTO(boolean isSuccess, String code, String message, HttpStatus httpStatus) {}
