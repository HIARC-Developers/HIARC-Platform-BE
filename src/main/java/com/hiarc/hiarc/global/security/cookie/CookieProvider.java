package com.hiarc.hiarc.global.security.cookie;

import com.hiarc.hiarc.global.properties.CookieProperties;
import com.hiarc.hiarc.global.properties.JwtProperties;
import jakarta.servlet.http.Cookie;
import jakarta.servlet.http.HttpServletRequest;
import java.util.Optional;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseCookie;
import org.springframework.stereotype.Component;
import org.springframework.web.util.WebUtils;

@Component
@RequiredArgsConstructor
public class CookieProvider {

    private final CookieProperties cookieProperties;
    private final JwtProperties jwtProperties;

    public ResponseCookie generateAccessTokenCookie(String accessToken) {
        return ResponseCookie.from(cookieProperties.accessCookieName(), accessToken)
                .maxAge(jwtProperties.accessTokenExpSeconds())
                .domain(cookieProperties.domain())
                .path("/")
                .secure(true)
                .httpOnly(true)
                .sameSite("None")
                .build();
    }

    public ResponseCookie generateRefreshTokenCookie(String refreshToken) {
        return ResponseCookie.from(cookieProperties.refreshCookieName(), refreshToken)
                .maxAge(jwtProperties.refreshTokenExpSeconds())
                .domain(cookieProperties.domain())
                .path("/auth/refresh")
                .secure(true)
                .httpOnly(true)
                .sameSite("None")
                .build();
    }

    public ResponseCookie generateExpiredAccessTokenCookie() {
        return ResponseCookie.from(cookieProperties.accessCookieName(), "")
                .maxAge(0)
                .domain(cookieProperties.domain())
                .path("/")
                .secure(true)
                .httpOnly(true)
                .sameSite("None")
                .build();
    }

    public ResponseCookie generateExpiredRefreshTokenCookie() {
        return ResponseCookie.from(cookieProperties.refreshCookieName(), "")
                .maxAge(0)
                .domain(cookieProperties.domain())
                .path("/auth/refresh")
                .secure(true)
                .httpOnly(true)
                .sameSite("None")
                .build();
    }

    // CookieService로 이동해야함
    public Optional<String> extractValueFromCookie(HttpServletRequest request, String name) {
        return Optional.ofNullable(WebUtils.getCookie(request, name)).map(Cookie::getValue);
    }
}
