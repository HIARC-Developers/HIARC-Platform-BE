package com.hiarc.hiarc.global.common.exception;

import com.hiarc.hiarc.global.common.apiPayload.ApiResponse;
import com.hiarc.hiarc.global.common.apiPayload.code.BaseErrorCode;
import com.hiarc.hiarc.global.common.apiPayload.code.status.ErrorStatus;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.ConstraintViolation;
import jakarta.validation.ConstraintViolationException;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.validation.FieldError;
import org.springframework.web.HttpRequestMethodNotSupportedException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.MissingRequestCookieException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;

@Slf4j
@RestControllerAdvice
public class GlobalExceptionHandler {

    private String getRequestInfo() {
        try {
            ServletRequestAttributes attributes =
                    (ServletRequestAttributes) RequestContextHolder.getRequestAttributes();
            if (attributes != null) {
                HttpServletRequest request = attributes.getRequest();
                return String.format("[%s] %s", request.getMethod(), request.getRequestURI());
            }
        } catch (Exception e) {
            log.debug("요청 정보를 가져올 수 없습니다: {}", e.getMessage());
        }
        return "[알 수 없는 요청]";
    }

    @ExceptionHandler(GeneralException.class)
    public ResponseEntity<ApiResponse<Void>> handleGeneralException(GeneralException e) {
        String requestInfo = getRequestInfo();
        log.warn(
                "GeneralException 발생: {} - code={}, message={}",
                requestInfo,
                e.getCode().getReason().code(),
                e.getMessage());
        BaseErrorCode errorCode = e.getCode();
        ApiResponse<Void> errorResponse = ApiResponse.of(errorCode, null);
        return new ResponseEntity<>(
                errorResponse, errorCode.getReasonHttpStatus().httpStatus());
    }

    @ExceptionHandler(MethodArgumentNotValidException.class)
    public ResponseEntity<ApiResponse<List<String>>> handleValidationExceptions(MethodArgumentNotValidException e) {
        String requestInfo = getRequestInfo();
        List<String> errors = e.getBindingResult().getFieldErrors().stream()
                .map(FieldError::getDefaultMessage)
                .collect(Collectors.toList());

        log.warn("Validation 오류 발생: {} - {}", requestInfo, errors);

        BaseErrorCode errorCode = ErrorStatus.BAD_REQUEST;
        ApiResponse<List<String>> errorResponse = ApiResponse.of(errorCode, errors);
        return new ResponseEntity<>(
                errorResponse, errorCode.getReasonHttpStatus().httpStatus());
    }

    @ExceptionHandler(ConstraintViolationException.class)
    public ResponseEntity<ApiResponse<List<String>>> handleConstraintViolationExceptions(
            ConstraintViolationException e) {
        String requestInfo = getRequestInfo();
        Set<ConstraintViolation<?>> violations = e.getConstraintViolations();
        List<String> errors =
                violations.stream().map(ConstraintViolation::getMessage).collect(Collectors.toList());

        log.warn("Constraint Validation 오류 발생: {} - {}", requestInfo, errors);

        BaseErrorCode errorCode = ErrorStatus.BAD_REQUEST;
        ApiResponse<List<String>> errorResponse = ApiResponse.of(errorCode, errors);
        return new ResponseEntity<>(
                errorResponse, errorCode.getReasonHttpStatus().httpStatus());
    }

    @ExceptionHandler(HttpRequestMethodNotSupportedException.class)
    public ResponseEntity<ApiResponse<String>> handleHttpRequestMethodNotSupportedException(
            HttpRequestMethodNotSupportedException e) {
        String requestInfo = getRequestInfo();
        String supportedMethods = String.join(", ", e.getSupportedMethods());
        String errorMessage = String.format("지원되지 않는 HTTP 메서드입니다. 지원되는 메서드: %s", supportedMethods);

        log.warn("지원되지 않는 HTTP 메서드 요청: {} - 요청 메서드: {}, 지원되는 메서드: {}", requestInfo, e.getMethod(), supportedMethods);

        BaseErrorCode errorCode = ErrorStatus.BAD_REQUEST;
        ApiResponse<String> errorResponse = ApiResponse.of(errorCode, errorMessage);
        return new ResponseEntity<>(
                errorResponse, errorCode.getReasonHttpStatus().httpStatus());
    }

    @ExceptionHandler(MissingRequestCookieException.class)
    public ResponseEntity<ApiResponse<String>> handleMissingRequestCookieException(MissingRequestCookieException e) {
        String requestInfo = getRequestInfo();
        String errorMessage = String.format("요청에 필요한 쿠키가 누락되었습니다: %s", e.getCookieName());

        log.warn("Missing Request Cookie 오류 발생: {} - 누락된 쿠키: {}", requestInfo, e.getCookieName());

        BaseErrorCode errorCode = ErrorStatus.BAD_REQUEST;
        ApiResponse<String> errorResponse = ApiResponse.of(errorCode, errorMessage);
        return new ResponseEntity<>(
                errorResponse, errorCode.getReasonHttpStatus().httpStatus());
    }

    @ExceptionHandler(AccessDeniedException.class)
    public ResponseEntity<ApiResponse<Void>> handleAccessDeniedException(AccessDeniedException e) {
        String requestInfo = getRequestInfo();
        log.warn("AccessDeniedException 발생: {} - message={}", requestInfo, e.getMessage());

        BaseErrorCode errorCode = ErrorStatus.FORBIDDEN;
        ApiResponse<Void> errorResponse = ApiResponse.of(errorCode, null);
        return new ResponseEntity<>(
                errorResponse, errorCode.getReasonHttpStatus().httpStatus());
    }

    @ExceptionHandler(RuntimeException.class)
    public ResponseEntity<ApiResponse<Void>> handleRuntimeException(RuntimeException e) {
        String requestInfo = getRequestInfo();
        // RuntimeException이 발생하면 INTERNAL_SERVER_ERROR로 처리
        log.error(
                "RuntimeException 발생: {} - message={}, stackTrace={}",
                requestInfo,
                e.getMessage(),
                e.getStackTrace(),
                e);
        BaseErrorCode errorCode = ErrorStatus.INTERNAL_SERVER_ERROR;
        ApiResponse<Void> errorResponse = ApiResponse.of(errorCode, null);
        return new ResponseEntity<>(
                errorResponse, errorCode.getReasonHttpStatus().httpStatus());
    }
}
