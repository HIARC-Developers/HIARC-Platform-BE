package com.hiarc.Hiting.domain.auth.controller;

import com.hiarc.Hiting.domain.auth.dto.LoginRequest;
import com.hiarc.Hiting.domain.auth.dto.LoginResponse;
import com.hiarc.Hiting.domain.auth.service.AuthService;
import com.hiarc.Hiting.global.common.apiPayload.ApiResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/auth")
@RequiredArgsConstructor
public class AuthController {

    private final AuthService authService;

    //로그인
    @PostMapping("/login")
    public ResponseEntity<ApiResponse<Void>> login(@RequestBody LoginRequest request) {
        LoginResponse response = authService.login(request);
        return ResponseEntity.ok()
                .header(HttpHeaders.SET_COOKIE, response.accessTokenCookie().toString())
                .header(HttpHeaders.SET_COOKIE, response.refreshTokenCookie().toString())
                .body(ApiResponse.onSuccess());
    }
}
