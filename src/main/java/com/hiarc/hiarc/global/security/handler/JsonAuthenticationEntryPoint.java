package com.hiarc.hiarc.global.security.handler;

import com.hiarc.hiarc.global.common.apiPayload.ApiResponse;
import com.hiarc.hiarc.global.common.apiPayload.code.BaseErrorCode;
import com.hiarc.hiarc.global.security.jwt.JwtAuthenticationFailure;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.MediaType;
import org.springframework.security.core.AuthenticationException;
import org.springframework.security.web.AuthenticationEntryPoint;
import org.springframework.stereotype.Component;
import tools.jackson.databind.ObjectMapper;

/** 미인증 요청(401)을 GlobalExceptionHandler와 동일한 ApiResponse 형식으로 응답한다. */
@Slf4j
@Component
@RequiredArgsConstructor
public class JsonAuthenticationEntryPoint implements AuthenticationEntryPoint {

    private final ObjectMapper objectMapper;

    @Override
    public void commence(
            HttpServletRequest request, HttpServletResponse response, AuthenticationException authException)
            throws IOException, ServletException {
        String requestInfo = String.format("[%s] %s", request.getMethod(), request.getRequestURI());

        log.warn("AuthenticationException 발생: {} - message={}", requestInfo, authException.getMessage());

        // 필터가 기록한 실패 사유(만료/변조 등)가 있으면 그 코드로, 없으면 토큰 누락으로 응답
        BaseErrorCode errorCode = JwtAuthenticationFailure.resolve(request);
        ApiResponse<Void> errorResponse = ApiResponse.of(errorCode, null);

        response.setStatus(HttpServletResponse.SC_UNAUTHORIZED);
        response.setContentType(MediaType.APPLICATION_JSON_VALUE);
        response.setCharacterEncoding("UTF-8");
        response.getWriter().write(objectMapper.writeValueAsString(errorResponse));
    }
}
