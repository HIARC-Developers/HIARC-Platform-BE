package com.hiarc.hiarc.global.security.jwt;

import com.hiarc.hiarc.global.common.apiPayload.code.status.ErrorStatus;
import com.hiarc.hiarc.global.common.exception.GeneralException;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;

/**
 * {@link JwtAuthenticationFilter} 는 토큰이 무효해도 요청을 끊지 않고(만료 쿠키로 공개 엔드포인트가 깨지는 것 방지) 실패 사유만
 * request attribute 에 기록. 401 응답 시점(EntryPoint·GlobalExceptionHandler·서비스)에 읽어 만료·변조·누락 코드를 구분
 */
public final class JwtAuthenticationFailure {

    private static final String ATTRIBUTE = JwtAuthenticationFailure.class.getName();

    private JwtAuthenticationFailure() {}

    public static void record(HttpServletRequest request, ErrorStatus status) {
        request.setAttribute(ATTRIBUTE, status);
    }

    /** 기록된 실패 사유가 없으면 토큰 미제시로 간주해 {@code JWT_TOKEN_MISSING} 반환 */
    public static ErrorStatus resolve(HttpServletRequest request) {
        return request.getAttribute(ATTRIBUTE) instanceof ErrorStatus status ? status : ErrorStatus.JWT_TOKEN_MISSING;
    }

    /** 요청 컨텍스트 밖(테스트·비웹 스레드)에서는 {@code JWT_TOKEN_MISSING} 반환 */
    public static ErrorStatus resolveCurrent() {
        return RequestContextHolder.getRequestAttributes() instanceof ServletRequestAttributes attributes
                ? resolve(attributes.getRequest())
                : ErrorStatus.JWT_TOKEN_MISSING;
    }

    /** 미인증 상태에서 던질 401 예외. 기록된 실패 사유가 있으면 그 코드 사용 */
    public static GeneralException unauthorized() {
        return new GeneralException(resolveCurrent());
    }
}
