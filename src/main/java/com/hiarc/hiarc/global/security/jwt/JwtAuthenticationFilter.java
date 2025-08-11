package com.hiarc.hiarc.global.security.jwt;

import com.hiarc.hiarc.global.common.apiPayload.code.status.ErrorStatus;
import com.hiarc.hiarc.global.common.exception.GeneralException;
import com.hiarc.hiarc.global.security.UserPrincipal;
import com.hiarc.hiarc.global.security.cookie.CookieProvider;
import io.jsonwebtoken.Claims;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

@Component
@RequiredArgsConstructor
public class JwtAuthenticationFilter extends OncePerRequestFilter {

    private final JwtService jwtService;
    private final CookieProvider cookieProvider;

    // JWT 인증이 필요없는 공개 API 전용
    private static final List<String> EXCLUDED_URLS = List.of(
            "/v3/api-docs", // OpenAPI JSON
            "/v3/api-docs/", // JSON 서브 경로
            "/swagger-ui.html", // Swagger UI 진입점
            "/swagger-ui/", // Swagger 리소스
            "/swagger-resources", // Swagger 리소스 목록
            "/swagger-resources/", // Swagger 리소스 서브 경로
            "/oauth2/", // OAuth2 관련
            "/login/", // 로그인 관련
            "/auth/refresh", // 토큰 갱신 (AccessToken 불필요)
            "/auth/refresh/logout" // 로그아웃 (AccessToken 불필요)
            );

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain filterChain)
            throws ServletException, IOException {

        for (String url : EXCLUDED_URLS) {
            if (request.getRequestURI().startsWith(url)) {
                filterChain.doFilter(request, response);
                return;
            }
        }

        String accessToken = cookieProvider
                .extractValueFromCookie(request, "access")
                .orElseThrow(() -> new GeneralException(ErrorStatus.JWT_TOKEN_MISSING_FROM_COOKIE));

        Authentication authentication = getAuthentication(accessToken);
        SecurityContextHolder.getContext().setAuthentication(authentication);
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
