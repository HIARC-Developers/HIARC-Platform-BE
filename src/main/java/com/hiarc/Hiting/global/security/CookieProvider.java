package com.hiarc.Hiting.global.security;

import jakarta.servlet.http.Cookie;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.http.ResponseCookie;
import org.springframework.stereotype.Component;
import org.springframework.web.util.WebUtils;

import java.util.Optional;

@Component
public class CookieProvider {

    public ResponseCookie generateCookie(String name, String value, Long maxAge) {
        return ResponseCookie.from(name, value)
                .maxAge(maxAge)
                .domain("hi-rating.co.kr")
                .path("/")
                .secure(true)
                .httpOnly(true)
                .sameSite("Lax")
                .build();
    }

    public Optional<String> extractValueFromCookie(HttpServletRequest request, String name) {
        return Optional.ofNullable(WebUtils.getCookie(request, name)).map(Cookie::getValue);
    }
}
