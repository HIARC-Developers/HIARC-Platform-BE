package com.hiarc.hiarc.global.security.jwt;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.hiarc.hiarc.global.common.apiPayload.ApiResponse;
import com.hiarc.hiarc.global.common.apiPayload.code.status.ErrorStatus;
import com.hiarc.hiarc.global.common.exception.GeneralException;
import io.jsonwebtoken.ExpiredJwtException;
import io.jsonwebtoken.JwtException;
import io.jsonwebtoken.MalformedJwtException;
import io.jsonwebtoken.UnsupportedJwtException;
import io.jsonwebtoken.security.SignatureException;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

@Slf4j
@Component
@RequiredArgsConstructor
public class JwtExceptionFilter extends OncePerRequestFilter {

    private final ObjectMapper objectMapper;

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain filterChain)
            throws ServletException, IOException {
        try {
            filterChain.doFilter(request, response);
        } catch (ExpiredJwtException e) {
            log.error("JWT 토큰 만료: {}", e.getMessage());
            handleJwtException(response, ErrorStatus.EXPIRED_ACCESS_TOKEN, e);
        } catch (MalformedJwtException e) {
            log.error("JWT 토큰 형식 오류: {}", e.getMessage());
            handleJwtException(response, ErrorStatus.MALFORMED_JWT_TOKEN, e);
        } catch (UnsupportedJwtException e) {
            log.error("지원하지 않는 JWT 토큰: {}", e.getMessage());
            handleJwtException(response, ErrorStatus.UNSUPPORTED_JWT_TOKEN, e);
        } catch (SignatureException e) {
            log.error("JWT 서명 오류: {}", e.getMessage());
            handleJwtException(response, ErrorStatus.JWT_SIGNATURE_EXCEPTION, e);
        } catch (JwtException e) {
            log.error("JWT 토큰 오류: {}", e.getMessage());
            handleJwtException(response, ErrorStatus.JWT_TOKEN_INVALID, e);
        } catch (GeneralException e) {
            log.error(
                    "GeneralException 발생: code={}, message={}",
                    e.getErrorReason().getCode(),
                    e.getErrorReason().getMessage());
            handleGeneralException(response, e);
        }
    }

    private void handleJwtException(HttpServletResponse response, ErrorStatus errorStatus, Exception e)
            throws IOException {
        response.setCharacterEncoding("UTF-8");
        response.setContentType(MediaType.APPLICATION_JSON_VALUE);
        response.setStatus(errorStatus.getReasonHttpStatus().getHttpStatus().value());

        ApiResponse<Void> errorResponse = ApiResponse.of(errorStatus, null);
        String jsonResponse = objectMapper.writeValueAsString(errorResponse);

        log.debug("JWT 예외 응답: {}", jsonResponse);
        response.getWriter().write(jsonResponse);
    }

    private void handleGeneralException(HttpServletResponse response, GeneralException e) throws IOException {
        response.setCharacterEncoding("UTF-8");
        response.setContentType(MediaType.APPLICATION_JSON_VALUE);
        response.setStatus(e.getErrorReasonHttpStatus().getHttpStatus().value());

        ApiResponse<Void> errorResponse = ApiResponse.of(e.getErrorReason(), null);
        String jsonResponse = objectMapper.writeValueAsString(errorResponse);

        log.debug("GeneralException 응답: {}", jsonResponse);
        response.getWriter().write(jsonResponse);
    }
}
