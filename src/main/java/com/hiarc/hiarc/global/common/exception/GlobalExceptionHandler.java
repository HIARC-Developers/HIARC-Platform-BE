package com.hiarc.hiarc.global.common.exception;

import com.hiarc.hiarc.global.common.apiPayload.ApiResponse;
import com.hiarc.hiarc.global.common.apiPayload.code.BaseErrorCode;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

@RestControllerAdvice
public class GlobalExceptionHandler {
    @ExceptionHandler(NotFoundException.class)
    public ResponseEntity<ApiResponse<Void>> handleNotFoundException(NotFoundException e) {
        BaseErrorCode errorCode = e.getCode();
        ApiResponse<Void> errorResponse = ApiResponse.of(errorCode, null);
        return new ResponseEntity<>(
                errorResponse, errorCode.getReasonHttpStatus().getHttpStatus());
    }

    @ExceptionHandler(GeneralException.class)
    public ResponseEntity<ApiResponse<Void>> handleGeneralException(GeneralException e) {
        BaseErrorCode errorCode = e.getCode();
        ApiResponse<Void> errorResponse = ApiResponse.of(errorCode, null);
        return new ResponseEntity<>(
                errorResponse, errorCode.getReasonHttpStatus().getHttpStatus());
    }
}
