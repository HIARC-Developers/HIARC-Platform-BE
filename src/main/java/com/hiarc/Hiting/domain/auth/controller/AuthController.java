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
    public ResponseEntity<LoginResponse> login(@RequestBody LoginRequest request) {
        return ResponseEntity.ok(authService.login(request));
    }
}
