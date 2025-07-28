package com.hiarc.hiarc.domain.auth.api;

import com.hiarc.hiarc.domain.auth.application.AuthService;
import com.hiarc.hiarc.domain.auth.dto.request.SignupRequest;
import com.hiarc.hiarc.domain.auth.dto.response.MyInfoResponse;
import jakarta.servlet.http.Cookie;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/auth")
@RequiredArgsConstructor
public class AuthController {

    private final AuthService authService;

    @PostMapping("/signup")
    public ResponseEntity<Void> signup(@RequestBody SignupRequest request) {
        authService.signup(request);
        return ResponseEntity.ok().build();
    }

    @GetMapping("/me")
    public ResponseEntity<MyInfoResponse> getMyInfo() {
        return ResponseEntity.ok(authService.getMyInfo());
    }

    @PostMapping("/refresh")
    public ResponseEntity<Void> refreshJwtAndRotate(
            @CookieValue("refresh") Cookie refreshTokenCookie, HttpServletResponse response) {
        authService.refreshJwtAndRotate(refreshTokenCookie, response);
        return ResponseEntity.ok().build();
    }

    @PostMapping("/refresh/logout")
    public ResponseEntity<Void> logout(
            @CookieValue("access") Cookie accessTokenCookie,
            @CookieValue("refresh") Cookie refreshTokenCookie,
            HttpServletResponse response) {
        authService.logout(accessTokenCookie, refreshTokenCookie, response);
        return ResponseEntity.ok().build();
    }
}
