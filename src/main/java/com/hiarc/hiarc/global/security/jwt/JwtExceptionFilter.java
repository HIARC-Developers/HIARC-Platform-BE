package com.hiarc.hiarc.global.security.jwt;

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
import tools.jackson.databind.ObjectMapper;

/**
 * Security 체인에서 올라온 JWT 예외를 JSON 응답으로 바꾸는 필터.
 *
 * <p><b>로그 레벨 규율</b>: 만료·형식 오류·미지원 토큰은 정상적인 클라이언트 사유라 {@code INFO} 로 남긴다.
 * 이것들을 {@code ERROR} 로 두면 에러율 알람의 신호가 평상시 트래픽으로 미리 오염된다.
 * {@link SignatureException} 만 {@code WARN} 이다 — 서명 불일치는 위조 시도일 수 있다.
 */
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
            // 액세스 토큰 만료는 정상적인 클라이언트 이벤트다 — 재발급 흐름의 시작점이지 장애가 아니다.
            log.info("JWT 토큰 만료: {}", e.getMessage());
            handleJwtException(response, ErrorStatus.EXPIRED_ACCESS_TOKEN, e);
        } catch (MalformedJwtException e) {
            log.info("JWT 토큰 형식 오류: {}", e.getMessage());
            handleJwtException(response, ErrorStatus.MALFORMED_JWT_TOKEN, e);
        } catch (UnsupportedJwtException e) {
            log.info("지원하지 않는 JWT 토큰: {}", e.getMessage());
            handleJwtException(response, ErrorStatus.UNSUPPORTED_JWT_TOKEN, e);
        } catch (SignatureException e) {
            // 서명 불일치만 WARN 으로 남긴다 — 위조 시도 신호일 수 있어 눈에 띄어야 한다.
            log.warn("JWT 서명 오류: {}", e.getMessage());
            handleJwtException(response, ErrorStatus.JWT_SIGNATURE_EXCEPTION, e);
        } catch (JwtException e) {
            log.info("JWT 토큰 오류: {}", e.getMessage());
            handleJwtException(response, ErrorStatus.JWT_TOKEN_INVALID, e);
        } catch (GeneralException e) {
            log.info(
                    "GeneralException 발생: code={}, message={}",
                    e.getErrorReason().code(),
                    e.getErrorReason().message());
            handleGeneralException(response, e);
        }
    }

    private void handleJwtException(HttpServletResponse response, ErrorStatus errorStatus, Exception e)
            throws IOException {
        response.setCharacterEncoding("UTF-8");
        response.setContentType(MediaType.APPLICATION_JSON_VALUE);
        response.setStatus(errorStatus.getReasonHttpStatus().httpStatus().value());

        ApiResponse<Void> errorResponse = ApiResponse.of(errorStatus, null);
        String jsonResponse = objectMapper.writeValueAsString(errorResponse);

        log.debug("JWT 예외 응답: {}", jsonResponse);
        response.getWriter().write(jsonResponse);
    }

    private void handleGeneralException(HttpServletResponse response, GeneralException e) throws IOException {
        response.setCharacterEncoding("UTF-8");
        response.setContentType(MediaType.APPLICATION_JSON_VALUE);
        response.setStatus(e.getErrorReasonHttpStatus().httpStatus().value());

        ApiResponse<Void> errorResponse = ApiResponse.of(e.getCode(), null);
        String jsonResponse = objectMapper.writeValueAsString(errorResponse);

        log.debug("GeneralException 응답: {}", jsonResponse);
        response.getWriter().write(jsonResponse);
    }
}
