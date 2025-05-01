package com.hiarc.Hiting.domain.auth.dto;

import org.springframework.http.ResponseCookie;

public record LoginResponse(ResponseCookie accessTokenCookie, ResponseCookie refreshTokenCookie) {

    public static LoginResponse from(ResponseCookie accessTokenCookie, ResponseCookie refreshTokenCookie) {
        return new LoginResponse(accessTokenCookie, refreshTokenCookie);
    }
}
