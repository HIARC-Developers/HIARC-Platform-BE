package com.hiarc.hiarc.global.security.cookie;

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

    private final JwtProperties jwtProperties;

    // test 서버용 test.hiarc-official.com 입니다.
    // TODO: prod 서버로 배포 시 변경 필요합니다.
    // spring profile 활용하여 @ConfigurationProperties로 domain 받아오는 방식을 구현하거나, env file을 설정해야 합니다.

    // local test 시에, http라면 secure(false)로 설정, domain 설정은 빼주세요.

    public ResponseCookie generateAccessTokenCookie(String accessToken) {
        return ResponseCookie.from("access", accessToken)
                .maxAge(jwtProperties.accessTokenExpSeconds())
                .domain("test.hiarc-official.com")
                .path("/")
                .secure(true) // prod, test: true, local: false
                .httpOnly(true)
                .sameSite("None") // prod, test: None, local: Lax
                .build();
    }

    public ResponseCookie generateRefreshTokenCookie(String refreshToken) {
        return ResponseCookie.from("refresh", refreshToken)
                .maxAge(jwtProperties.refreshTokenExpSeconds())
                .domain("test.hiarc-official.com")
                .path("/auth/refresh")
                .secure(true) // prod, test: true, local: false
                .httpOnly(true)
                .sameSite("None") // prod, test: None, local: Lax
                .build();
    }

    public ResponseCookie generateExpiredCookie(Cookie cookie) {
        return ResponseCookie.from(cookie.getName(), "")
                .maxAge(0)
                .domain("test.hiarc-official.com")
                .path(cookie.getPath())
                .secure(true) // prod: true, local: false
                .httpOnly(true)
                .sameSite("None") // prod: None, local: Lax
                .build();
    }

    // Access 쿠키 전용 만료 메서드 추가
    public ResponseCookie generateExpiredAccessTokenCookie() {
        return ResponseCookie.from("access", "")
                .maxAge(0)
                .expiresAt(java.time.Instant.EPOCH) // 과거 시간으로 설정하여 즉시 만료
                .domain("test.hiarc-official.com")
                .path("/") // Access 쿠키는 전역 경로
                .secure(true)
                .httpOnly(true)
                .sameSite("None")
                .build();
    }

    // Refresh 쿠키 전용 만료 메서드 추가
    public ResponseCookie generateExpiredRefreshTokenCookie() {
        return ResponseCookie.from("refresh", "")
                .maxAge(0)
                .expiresAt(java.time.Instant.EPOCH) // 과거 시간으로 설정하여 즉시 만료
                .domain("test.hiarc-official.com")
                .path("/auth/refresh") // Refresh 쿠키는 특정 경로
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
