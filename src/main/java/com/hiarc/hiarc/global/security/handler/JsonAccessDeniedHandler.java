package com.hiarc.hiarc.global.security.handler;

import com.hiarc.hiarc.global.common.apiPayload.ApiResponse;
import com.hiarc.hiarc.global.common.apiPayload.code.BaseErrorCode;
import com.hiarc.hiarc.global.common.apiPayload.code.status.ErrorStatus;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.MediaType;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.web.access.AccessDeniedHandler;
import org.springframework.stereotype.Component;
import tools.jackson.databind.ObjectMapper;

/** 인증된 사용자의 인가 실패(403)를 GlobalExceptionHandler와 동일한 ApiResponse 형식으로 응답한다. */
@Slf4j
@Component
@RequiredArgsConstructor
public class JsonAccessDeniedHandler implements AccessDeniedHandler {

    private final ObjectMapper objectMapper;

    @Override
    public void handle(
            HttpServletRequest request, HttpServletResponse response, AccessDeniedException accessDeniedException)
            throws IOException, ServletException {
        String requestInfo = String.format("[%s] %s", request.getMethod(), request.getRequestURI());

        // 인가 실패는 공격 신호일 수 있어 warn — EXCEPTION.md 로그 규율
        log.warn("AccessDeniedException 발생: {} - message={}", requestInfo, accessDeniedException.getMessage());

        BaseErrorCode errorCode = ErrorStatus.FORBIDDEN;
        ApiResponse<Void> errorResponse = ApiResponse.of(errorCode, null);

        response.setStatus(HttpServletResponse.SC_FORBIDDEN);
        response.setContentType(MediaType.APPLICATION_JSON_VALUE);
        response.setCharacterEncoding("UTF-8");
        response.getWriter().write(objectMapper.writeValueAsString(errorResponse));
    }
}
