package com.hiarc.hiarc.global.common.exception;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import com.hiarc.hiarc.global.common.apiPayload.ApiResponse;
import com.hiarc.hiarc.global.common.apiPayload.code.status.ErrorStatus;
import com.hiarc.hiarc.global.security.jwt.JwtAuthenticationFailure;
import com.hiarc.hiarc.global.solvedac.exception.SolvedAcRateLimitedException;
import com.hiarc.hiarc.global.solvedac.exception.SolvedAcUnavailableException;
import jakarta.validation.ConstraintViolation;
import jakarta.validation.ConstraintViolationException;
import java.time.Duration;
import java.util.List;
import java.util.Set;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.core.MethodParameter;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.validation.BeanPropertyBindingResult;
import org.springframework.validation.FieldError;
import org.springframework.web.HttpRequestMethodNotSupportedException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.MissingRequestCookieException;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;

/**
 * {@link GlobalExceptionHandler} 단위 테스트.
 *
 * <p>요청 컨텍스트(RequestContextHolder) 없이 핸들러 메서드를 직접 호출한다 — 요청 정보는 "[알 수 없는 요청]"으로 로깅되고 응답 본문에는 영향이
 * 없다.
 */
class GlobalExceptionHandlerTest {

    private final GlobalExceptionHandler handler = new GlobalExceptionHandler();

    @SuppressWarnings("unused")
    private void sample(String arg) {}

    private MethodParameter methodParameter() throws NoSuchMethodException {
        return new MethodParameter(GlobalExceptionHandlerTest.class.getDeclaredMethod("sample", String.class), 0);
    }

    @Test
    @DisplayName("GeneralException은 에러 코드의 HTTP 상태·코드로 응답한다")
    void generalException_mapsErrorCode() {
        GeneralException e = new GeneralException(ErrorStatus.STUDY_LECTURE_NOT_FOUND);

        ResponseEntity<ApiResponse<Void>> response = handler.handleGeneralException(e);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.NOT_FOUND);
        assertThat(response.getBody().isSuccess()).isFalse();
        assertThat(response.getBody().getCode()).isEqualTo("STUDY4013");
    }

    @Test
    @DisplayName("@Valid 필드 오류는 메시지를 합쳐 400으로 응답한다")
    void methodArgumentNotValid_joinsFieldErrors() throws NoSuchMethodException {
        BeanPropertyBindingResult bindingResult = new BeanPropertyBindingResult(new Object(), "request");
        bindingResult.addError(new FieldError("request", "name", "이름은 필수입니다."));
        bindingResult.addError(new FieldError("request", "email", "이메일 형식이 아닙니다."));
        MethodArgumentNotValidException e = new MethodArgumentNotValidException(methodParameter(), bindingResult);

        ResponseEntity<ApiResponse<Void>> response = handler.handleValidationExceptions(e);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
        assertThat(response.getBody().getCode()).isEqualTo("COMMON400");
        assertThat(response.getBody().getMessage()).contains("이름은 필수입니다.", "이메일 형식이 아닙니다.");
    }

    @Test
    @DisplayName("제약 조건 위반은 위반 메시지를 담아 400으로 응답한다")
    void constraintViolation_returnsMessages() {
        ConstraintViolation<?> violation = mock(ConstraintViolation.class);
        when(violation.getMessage()).thenReturn("값이 잘못되었습니다.");
        ConstraintViolationException e = new ConstraintViolationException(Set.of(violation));

        ResponseEntity<ApiResponse<Void>> response = handler.handleConstraintViolationExceptions(e);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
        assertThat(response.getBody().isSuccess()).isFalse();
        assertThat(response.getBody().getMessage()).isEqualTo("값이 잘못되었습니다.");
    }

    @Test
    @DisplayName("미지원 HTTP 메서드는 지원 메서드 목록과 함께 400으로 응답한다")
    void methodNotSupported_listsSupportedMethods() {
        HttpRequestMethodNotSupportedException e =
                new HttpRequestMethodNotSupportedException("PATCH", List.of("GET", "POST"));

        ResponseEntity<ApiResponse<String>> response = handler.handleHttpRequestMethodNotSupportedException(e);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
        assertThat(response.getBody().getData()).contains("GET, POST");
    }

    @Test
    @DisplayName("필수 쿠키 누락은 쿠키 이름과 함께 400으로 응답한다")
    void missingCookie_containsCookieName() throws NoSuchMethodException {
        MissingRequestCookieException e = new MissingRequestCookieException("access_token", methodParameter());

        ResponseEntity<ApiResponse<String>> response = handler.handleMissingRequestCookieException(e);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
        assertThat(response.getBody().getData()).contains("access_token");
    }

    @Test
    @DisplayName("인증된 사용자의 AccessDeniedException은 403으로 응답한다")
    void accessDenied_authenticated_returnsForbidden() {
        SecurityContextHolder.getContext()
                .setAuthentication(new UsernamePasswordAuthenticationToken("1", null, List.of()));
        try {
            ResponseEntity<ApiResponse<Void>> response =
                    handler.handleAccessDeniedException(new AccessDeniedException("접근 거부"));

            assertThat(response.getStatusCode()).isEqualTo(HttpStatus.FORBIDDEN);
            assertThat(response.getBody().getCode()).isEqualTo("COMMON403");
        } finally {
            SecurityContextHolder.clearContext();
        }
    }

    @Test
    @DisplayName("익명 사용자의 AccessDeniedException은 401 토큰 누락으로 응답한다")
    void accessDenied_anonymous_returnsUnauthorized() {
        ResponseEntity<ApiResponse<Void>> response =
                handler.handleAccessDeniedException(new AccessDeniedException("접근 거부"));

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.UNAUTHORIZED);
        assertThat(response.getBody().getCode()).isEqualTo("AUTH4008");
    }

    @Test
    @DisplayName("익명 사용자라도 필터가 만료를 기록했으면 401 만료 코드로 응답한다")
    void accessDenied_anonymousWithExpiredToken_returnsExpiredCode() {
        MockHttpServletRequest request = new MockHttpServletRequest();
        JwtAuthenticationFailure.record(request, ErrorStatus.EXPIRED_ACCESS_TOKEN);
        RequestContextHolder.setRequestAttributes(new ServletRequestAttributes(request));
        try {
            ResponseEntity<ApiResponse<Void>> response =
                    handler.handleAccessDeniedException(new AccessDeniedException("접근 거부"));

            assertThat(response.getStatusCode()).isEqualTo(HttpStatus.UNAUTHORIZED);
            assertThat(response.getBody().getCode()).isEqualTo("AUTH4003");
        } finally {
            RequestContextHolder.resetRequestAttributes();
        }
    }

    @Test
    @DisplayName("RuntimeException은 500으로 응답한다")
    void runtimeException_returnsInternalServerError() {
        ResponseEntity<ApiResponse<Void>> response = handler.handleRuntimeException(new IllegalStateException("boom"));

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.INTERNAL_SERVER_ERROR);
        assertThat(response.getBody().getCode()).isEqualTo("COMMON500");
    }

    @Test
    @DisplayName("solved.ac 요청 한도는 503 과 Retry-After(초, 올림)로 응답한다")
    void solvedAcRateLimited_returnsRetryAfter() {
        ResponseEntity<ApiResponse<Void>> response =
                handler.handleSolvedAcRateLimitedException(new SolvedAcRateLimitedException(Duration.ofMillis(1500)));

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.SERVICE_UNAVAILABLE);
        assertThat(response.getHeaders().getFirst(HttpHeaders.RETRY_AFTER)).isEqualTo("2");
        assertThat(response.getBody().getCode()).isEqualTo("SOLVEDAC5031");
    }

    @Test
    @DisplayName("Retry-After 는 최소 1초다")
    void solvedAcRateLimited_retryAfterAtLeastOneSecond() {
        ResponseEntity<ApiResponse<Void>> response =
                handler.handleSolvedAcRateLimitedException(new SolvedAcRateLimitedException(Duration.ZERO));

        assertThat(response.getHeaders().getFirst(HttpHeaders.RETRY_AFTER)).isEqualTo("1");
    }

    @Test
    @DisplayName("그 밖의 solved.ac 예외는 GeneralException 으로 처리되어 502 가 된다")
    void solvedAcUnavailable_returnsBadGateway() {
        ResponseEntity<ApiResponse<Void>> response = handler.handleGeneralException(new SolvedAcUnavailableException());

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.BAD_GATEWAY);
        assertThat(response.getBody().getCode()).isEqualTo("SOLVEDAC5020");
    }
}
