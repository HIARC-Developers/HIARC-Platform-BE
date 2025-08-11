package com.hiarc.hiarc.global.common.exception;

import com.hiarc.hiarc.global.common.apiPayload.ApiResponse;
import com.hiarc.hiarc.global.common.apiPayload.code.BaseErrorCode;
import com.hiarc.hiarc.global.common.apiPayload.code.status.ErrorStatus;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

@Slf4j
@RestControllerAdvice
public class GlobalExceptionHandler {

    @ExceptionHandler(GeneralException.class)
    public ResponseEntity<ApiResponse<Void>> handleGeneralException(GeneralException e) {
        log.warn(
                "GeneralException 발생: code={}, message={}",
                e.getCode().getReason().getCode(),
                e.getMessage());
        BaseErrorCode errorCode = e.getCode();
        ApiResponse<Void> errorResponse = ApiResponse.of(errorCode, null);
        return new ResponseEntity<>(
                errorResponse, errorCode.getReasonHttpStatus().getHttpStatus());
    }

    @ExceptionHandler(RuntimeException.class)
    public ResponseEntity<ApiResponse<Void>> handleRuntimeException(RuntimeException e) {
        // RuntimeException이 발생하면 INTERNAL_SERVER_ERROR로 처리
        log.error("RuntimeException 발생: message={}, stackTrace={}", e.getMessage(), e.getStackTrace(), e);
        BaseErrorCode errorCode = ErrorStatus.INTERNAL_SERVER_ERROR;
        ApiResponse<Void> errorResponse = ApiResponse.of(errorCode, null);
        return new ResponseEntity<>(
                errorResponse, errorCode.getReasonHttpStatus().getHttpStatus());
    }
}
