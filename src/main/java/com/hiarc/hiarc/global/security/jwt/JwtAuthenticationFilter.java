package com.hiarc.hiarc.global.security.jwt;

import com.hiarc.hiarc.global.properties.CookieProperties;
import com.hiarc.hiarc.global.security.UserPrincipal;
import com.hiarc.hiarc.global.security.cookie.CookieProvider;
import io.jsonwebtoken.Claims;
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

    private final JwtService jwtService;
    private final CookieProvider cookieProvider;
    private final CookieProperties cookieProperties;

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain filterChain)
            throws ServletException, IOException {

        try {
            // 쿠키에서 access 토큰 추출 시도
            String accessToken = cookieProvider
                    .extractValueFromCookie(request, cookieProperties.accessCookieName())
                    .orElse(null);

            if (accessToken != null) {
                // 토큰이 존재하면 인증 처리
                Authentication authentication = getAuthentication(accessToken);
                SecurityContextHolder.getContext().setAuthentication(authentication);
                log.debug("JWT 토큰 인증 성공: {}", request.getRequestURI());
            } else {
                // 토큰이 없으면 조용히 통과 (Spring Security의 authorizeHttpRequests에서 처리)
                log.debug("JWT 토큰 없음, Spring Security 권한 검증으로 위임: {}", request.getRequestURI());
            }
        } catch (Exception e) {
            // 토큰 파싱 오류 등이 발생해도 조용히 통과
            log.debug(
                    "JWT 토큰 처리 중 오류 발생, Spring Security 권한 검증으로 위임: {} - {}", request.getRequestURI(), e.getMessage());
        }

        filterChain.doFilter(request, response);
    }

    private Authentication getAuthentication(String accessToken) {
        // JWT 토큰에서 Claims 추출
        final Claims claims = jwtService.getClaimsFromToken(accessToken);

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
