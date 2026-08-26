package com.hiarc.hiarc.global.security.jwt;

import com.hiarc.hiarc.global.common.apiPayload.code.status.ErrorStatus;
import com.hiarc.hiarc.global.common.exception.GeneralException;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;

/**
 * 토큰 인증 실패 사유 전달 채널.
 *
 * <p>{@link JwtAuthenticationFilter}는 토큰이 무효해도 요청을 끊지 않고(공개 엔드포인트가 만료 쿠키로 깨지면 안 된다) 실패 사유만 request
 * attribute에 남긴다. 401 응답 시점(EntryPoint·GlobalExceptionHandler·서비스 계층)에 이를 읽어 만료/변조/누락을 구분한 코드를 내려준다.
 */
public final class JwtAuthenticationFailure {

    private static final String ATTRIBUTE = JwtAuthenticationFailure.class.getName();

    private JwtAuthenticationFailure() {}

    public static void record(HttpServletRequest request, ErrorStatus status) {
        request.setAttribute(ATTRIBUTE, status);
    }

    /** 기록된 실패 사유를 반환한다. 없으면 토큰 미제시로 간주해 {@code JWT_TOKEN_MISSING}. */
    public static ErrorStatus resolve(HttpServletRequest request) {
        return request.getAttribute(ATTRIBUTE) instanceof ErrorStatus status ? status : ErrorStatus.JWT_TOKEN_MISSING;
    }

    /** 현재 요청 컨텍스트에서 실패 사유를 읽는다. 요청 컨텍스트 밖(테스트·비웹 스레드)에서는 {@code JWT_TOKEN_MISSING}. */
    public static ErrorStatus resolveCurrent() {
        return RequestContextHolder.getRequestAttributes() instanceof ServletRequestAttributes attributes
                ? resolve(attributes.getRequest())
                : ErrorStatus.JWT_TOKEN_MISSING;
    }

    /** 미인증 상태에서 던질 401 예외. 실패 사유가 기록돼 있으면 그 코드를 그대로 쓴다. */
    public static GeneralException unauthorized() {
        return new GeneralException(resolveCurrent());
    }
}
