package com.hiarc.Hiting.global.security;

import com.hiarc.Hiting.domain.auth.service.JwtService;
import com.hiarc.Hiting.global.properties.JwtProperties;
import io.jsonwebtoken.Claims;
import io.jsonwebtoken.ExpiredJwtException;
import io.jsonwebtoken.JwtException;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpHeaders;
import org.springframework.http.ResponseCookie;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;

@Component
@RequiredArgsConstructor
public class JwtAuthenticationFilter extends OncePerRequestFilter {

    private final JwtService jwtService;
    private final JwtProvider jwtProvider;
    private final JwtProperties jwtProperties;
    private final CookieProvider cookieProvider;

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain filterChain)
            throws ServletException, IOException {

        if (!request.getRequestURI().startsWith("/admin/")) {
            filterChain.doFilter(request, response);
            return;
        }

        String accessToken = cookieProvider.extractValueFromCookie(request, "access")
                .orElseThrow(() -> new ServletException("Missing access token")); // 수정 필요
        String refreshToken = cookieProvider.extractValueFromCookie(request, "refresh")
                .orElseThrow(() -> new ServletException("Missing refresh token"));

        try {
            Authentication authentication = getAuthentication(accessToken);
            SecurityContextHolder.getContext().setAuthentication(authentication);
            filterChain.doFilter(request, response);
        } catch (JwtException accessException) {
            try {
                String handle = jwtProvider.validateToken(refreshToken).getSubject();

                //AuthService의 login과 중복 로직.
                accessToken = jwtService.createAccessToken(handle);
                refreshToken = jwtService.createRefreshToken(handle);
                ResponseCookie accessTokenCookie =
                        cookieProvider.generateCookie("access", accessToken, jwtProperties.accessTokenExpTime());
                ResponseCookie refreshTokenCookie =
                        cookieProvider.generateCookie("refresh", refreshToken, jwtProperties.refreshTokenExpTime());
                response.addHeader(HttpHeaders.SET_COOKIE, accessTokenCookie.toString());
                response.addHeader(HttpHeaders.SET_COOKIE, refreshTokenCookie.toString());

                filterChain.doFilter(request, response);
            } catch (JwtException refreshException) {
                throw new ServletException("Invalid refresh token", refreshException);
            }
        }
    }

    // AT, RT DTO 구현해서 메서드 오버로딩
    private Authentication getAuthentication(String accessToken) {
        final Claims claims = jwtProvider.validateToken(accessToken);

        String studentId = claims.getSubject();
        // 수정 필요
        String memberRole = "ROLE_" + claims.get("role", String.class);

        UserDetails userDetails = new UserPrincipal(studentId, memberRole);
        return new UsernamePasswordAuthenticationToken(userDetails, null, userDetails.getAuthorities());
    }
}
