package com.hiarc.hiarc.global.security.jwt;

import com.hiarc.hiarc.global.common.apiPayload.code.status.ErrorStatus;
import com.hiarc.hiarc.global.properties.CookieProperties;
import com.hiarc.hiarc.global.security.UserPrincipal;
import com.hiarc.hiarc.global.security.cookie.CookieProvider;
import io.jsonwebtoken.Claims;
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
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

@Slf4j
@Component
@RequiredArgsConstructor
public class JwtAuthenticationFilter extends OncePerRequestFilter {

    private final JwtProvider jwtProvider;
    private final CookieProvider cookieProvider;
    private final CookieProperties cookieProperties;

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain filterChain)
            throws ServletException, IOException {

        String accessToken = cookieProvider
                .extractValueFromCookie(request, cookieProperties.accessCookieName())
                .orElse(null);

        // 토큰이 없거나 무효해도 요청을 끊지 않는다 — 공개 엔드포인트는 만료 쿠키로 깨지면 안 된다.
        // 실패 사유만 attribute에 남겨, 뒤의 인가 규칙이 차단할 때 401 코드를 세분화한다.
        if (accessToken != null) {
            try {
                Authentication authentication = getAuthentication(accessToken);
                SecurityContextHolder.getContext().setAuthentication(authentication);
            } catch (ExpiredJwtException e) {
                record(request, ErrorStatus.EXPIRED_ACCESS_TOKEN, e);
            } catch (MalformedJwtException e) {
                record(request, ErrorStatus.MALFORMED_JWT_TOKEN, e);
            } catch (UnsupportedJwtException e) {
                record(request, ErrorStatus.UNSUPPORTED_JWT_TOKEN, e);
            } catch (SignatureException e) {
                // 서명 불일치는 위조 신호일 수 있어 warn
                log.warn("JWT 서명 검증 실패: {} - {}", request.getRequestURI(), e.getMessage());
                JwtAuthenticationFailure.record(request, ErrorStatus.JWT_SIGNATURE_EXCEPTION);
            } catch (JwtException e) {
                record(request, ErrorStatus.JWT_TOKEN_INVALID, e);
            } catch (RuntimeException e) {
                // access 타입이 아니거나 클레임 구조가 어긋난 토큰
                record(request, ErrorStatus.INVALID_ACCESS_TOKEN, e);
            }
        }

        filterChain.doFilter(request, response);
    }

    private void record(HttpServletRequest request, ErrorStatus status, RuntimeException e) {
        log.info("JWT 인증 실패({}): {} - {}", status.name(), request.getRequestURI(), e.getMessage());
        JwtAuthenticationFailure.record(request, status);
    }

    private Authentication getAuthentication(String accessToken) {
        final Claims claims = jwtProvider.parseToken(accessToken);

        // refresh 토큰을 access 쿠키에 실어 보내는 우회를 막는다
        if (!"access".equals(claims.get("type", String.class))) {
            throw new IllegalArgumentException("access 타입 토큰이 아닙니다");
        }

        // 전환 전(구 member 번호) 토큰은 서명이 맞아도 받지 않는다. 역할 클레임을 그대로 믿게 되기 때문이다(#196).
        if (!JwtProvider.isMemberV3Token(claims)) {
            throw new IllegalArgumentException("전환 전에 발급된 토큰입니다");
        }

        Long memberId = Long.valueOf(claims.getSubject());
        String handle = claims.get("handle", String.class);

        // Spring Security의 hasRole() 메서드 사용을 위해 "ROLE_" 접두사 추가
        // MemberRole.ADMIN -> "ROLE_ADMIN"
        String memberRole = "ROLE_" + claims.get("memberRole", String.class);
        String adminRole = "ROLE_" + claims.get("adminRole", String.class);

        UserDetails userDetails = new UserPrincipal(memberId, handle, memberRole, adminRole);
        return new UsernamePasswordAuthenticationToken(userDetails, null, userDetails.getAuthorities());
    }
}
