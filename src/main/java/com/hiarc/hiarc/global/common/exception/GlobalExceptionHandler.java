package com.hiarc.hiarc.global.common.exception;

import com.hiarc.hiarc.global.common.apiPayload.ApiResponse;
import com.hiarc.hiarc.global.common.apiPayload.code.BaseErrorCode;
import com.hiarc.hiarc.global.common.apiPayload.code.status.ErrorStatus;
import com.hiarc.hiarc.global.security.jwt.JwtAuthenticationFailure;
import com.hiarc.hiarc.global.solvedac.exception.SolvedAcRateLimitedException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.ConstraintViolation;
import jakarta.validation.ConstraintViolationException;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpHeaders;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.authentication.AnonymousAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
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
        BaseErrorCode errorCode = e.getCode();

        // 같은 예외 타입이라도 502(LinearSolve 연동 실패)와 404(없는 리소스)는 성격이 다르다.
        // 4xx 를 WARN 으로 두면 향후 에러 알람의 신호가 정상 클라이언트 이벤트로 미리 오염된다.
        if (errorCode.getReasonHttpStatus().httpStatus().is5xxServerError()) {
            log.error(
                    "GeneralException 발생: {} - code={}, message={}",
                    requestInfo,
                    errorCode.getReason().code(),
                    e.getMessage(),
                    e);
        } else {
            log.info(
                    "GeneralException 발생: {} - code={}, message={}",
                    requestInfo,
                    errorCode.getReason().code(),
                    e.getMessage());
        }

        ApiResponse<Void> errorResponse = ApiResponse.of(errorCode, null);
        return new ResponseEntity<>(
                errorResponse, errorCode.getReasonHttpStatus().httpStatus());
    }

    /**
     * solved.ac 요청 한도에 걸렸다. 기다리면 풀리는 일시 상태라 사람이 개입할 일이 아니므로 다른 5xx 와 달리 WARN 으로 남기고, 언제 다시 시도하면 되는지
     * {@code Retry-After}(초, 올림)로 알려 준다.
     */
    @ExceptionHandler(SolvedAcRateLimitedException.class)
    public ResponseEntity<ApiResponse<Void>> handleSolvedAcRateLimitedException(SolvedAcRateLimitedException e) {
        String requestInfo = getRequestInfo();
        BaseErrorCode errorCode = e.getCode();
        long retryAfterSeconds = Math.max(1, (e.getRetryAfter().toMillis() + 999) / 1000);

        log.warn(
                "solved.ac 요청 한도로 처리하지 못함: {} - code={}, retryAfter={}s",
                requestInfo,
                errorCode.getReason().code(),
                retryAfterSeconds);

        return ResponseEntity.status(errorCode.getReasonHttpStatus().httpStatus())
                .header(HttpHeaders.RETRY_AFTER, String.valueOf(retryAfterSeconds))
                .body(ApiResponse.of(errorCode, null));
    }

    @ExceptionHandler(MethodArgumentNotValidException.class)
    public ResponseEntity<ApiResponse<Void>> handleValidationExceptions(MethodArgumentNotValidException e) {
        String requestInfo = getRequestInfo();
        List<String> errors = e.getBindingResult().getFieldErrors().stream()
                .map(FieldError::getDefaultMessage)
                .collect(Collectors.toList());

        log.info("Validation 오류 발생: {} - {}", requestInfo, errors);

        BaseErrorCode errorCode = ErrorStatus.BAD_REQUEST;
        ApiResponse<Void> errorResponse = ApiResponse.ofValidationErrors(errorCode, errors);
        return new ResponseEntity<>(
                errorResponse, errorCode.getReasonHttpStatus().httpStatus());
    }

    @ExceptionHandler(ConstraintViolationException.class)
    public ResponseEntity<ApiResponse<Void>> handleConstraintViolationExceptions(ConstraintViolationException e) {
        String requestInfo = getRequestInfo();
        Set<ConstraintViolation<?>> violations = e.getConstraintViolations();
        List<String> errors =
                violations.stream().map(ConstraintViolation::getMessage).collect(Collectors.toList());

        log.info("Constraint Validation 오류 발생: {} - {}", requestInfo, errors);

        BaseErrorCode errorCode = ErrorStatus.BAD_REQUEST;
        ApiResponse<Void> errorResponse = ApiResponse.ofValidationErrors(errorCode, errors);
        return new ResponseEntity<>(
                errorResponse, errorCode.getReasonHttpStatus().httpStatus());
    }

    @ExceptionHandler(HttpRequestMethodNotSupportedException.class)
    public ResponseEntity<ApiResponse<String>> handleHttpRequestMethodNotSupportedException(
            HttpRequestMethodNotSupportedException e) {
        String requestInfo = getRequestInfo();
        String supportedMethods = String.join(", ", e.getSupportedMethods());
        String errorMessage = String.format("지원되지 않는 HTTP 메서드입니다. 지원되는 메서드: %s", supportedMethods);

        log.info("지원되지 않는 HTTP 메서드 요청: {} - 요청 메서드: {}, 지원되는 메서드: {}", requestInfo, e.getMethod(), supportedMethods);

        BaseErrorCode errorCode = ErrorStatus.BAD_REQUEST;
        ApiResponse<String> errorResponse = ApiResponse.of(errorCode, errorMessage);
        return new ResponseEntity<>(
                errorResponse, errorCode.getReasonHttpStatus().httpStatus());
    }

    @ExceptionHandler(MissingRequestCookieException.class)
    public ResponseEntity<ApiResponse<String>> handleMissingRequestCookieException(MissingRequestCookieException e) {
        String requestInfo = getRequestInfo();
        String errorMessage = String.format("요청에 필요한 쿠키가 누락되었습니다: %s", e.getCookieName());

        log.info("Missing Request Cookie 오류 발생: {} - 누락된 쿠키: {}", requestInfo, e.getCookieName());

        BaseErrorCode errorCode = ErrorStatus.BAD_REQUEST;
        ApiResponse<String> errorResponse = ApiResponse.of(errorCode, errorMessage);
        return new ResponseEntity<>(
                errorResponse, errorCode.getReasonHttpStatus().httpStatus());
    }

    @ExceptionHandler(AccessDeniedException.class)
    public ResponseEntity<ApiResponse<Void>> handleAccessDeniedException(AccessDeniedException e) {
        String requestInfo = getRequestInfo();

        // 메서드 시큐리티(@PreAuthorize) 예외는 ExceptionTranslationFilter의 익명→401 분기를 우회해 여기로 온다.
        // 익명 사용자의 거부는 인가 실패가 아니라 인증 실패이므로 401로 응답한다 (미인증은 정상 클라이언트 이벤트라 info).
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        if (authentication == null || authentication instanceof AnonymousAuthenticationToken) {
            BaseErrorCode errorCode = JwtAuthenticationFailure.resolveCurrent();
            log.info("미인증 접근 거부: {} - message={}", requestInfo, e.getMessage());
            return new ResponseEntity<>(
                    ApiResponse.of(errorCode, null),
                    errorCode.getReasonHttpStatus().httpStatus());
        }

        log.warn("AccessDeniedException 발생: {} - message={}", requestInfo, e.getMessage());

        BaseErrorCode errorCode = ErrorStatus.FORBIDDEN;
        ApiResponse<Void> errorResponse = ApiResponse.of(errorCode, null);
        return new ResponseEntity<>(
                errorResponse, errorCode.getReasonHttpStatus().httpStatus());
    }

    @ExceptionHandler(RuntimeException.class)
    public ResponseEntity<ApiResponse<Void>> handleRuntimeException(RuntimeException e) {
        String requestInfo = getRequestInfo();
        // RuntimeException이 발생하면 INTERNAL_SERVER_ERROR로 처리.
        // 스택트레이스는 throwable 을 마지막 인자로 넘기면 logback 이 알아서 붙인다 —
        // e.getStackTrace() 를 포맷 인자로 넘기면 배열의 toString() 이 메시지에 박히고 트레이스가 두 번 찍힌다.
        log.error("RuntimeException 발생: {} - message={}", requestInfo, e.getMessage(), e);
        BaseErrorCode errorCode = ErrorStatus.INTERNAL_SERVER_ERROR;
        ApiResponse<Void> errorResponse = ApiResponse.of(errorCode, null);
        return new ResponseEntity<>(
                errorResponse, errorCode.getReasonHttpStatus().httpStatus());
    }
}
