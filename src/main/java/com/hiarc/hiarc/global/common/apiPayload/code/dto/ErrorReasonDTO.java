package com.hiarc.hiarc.global.common.apiPayload.code.dto;

import org.springframework.http.HttpStatus;

public record ErrorReasonDTO(boolean isSuccess, String code, String message, HttpStatus httpStatus) {}
