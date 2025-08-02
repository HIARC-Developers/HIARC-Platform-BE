package com.hiarc.hiarc.domain.auth.api;

import com.hiarc.hiarc.domain.auth.application.AuthService;
import com.hiarc.hiarc.domain.auth.dto.request.SignupRequest;
import com.hiarc.hiarc.domain.auth.dto.response.MyInfoResponse;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.http.Cookie;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

@Tag(name = "회원 가입 및 인증 정보", description = "인증 토큰 관련 API")
@RestController
@RequestMapping("/auth")
@RequiredArgsConstructor
public class AuthController {

    private final AuthService authService;

    // TODO: 솔브드 연결 및 개발 필요
    @Operation(summary = "Boj Handle 유효성 검사", description = "핸들이 중복되거나 존재하는지 검증합니다.")
    @GetMapping("/valid-handle")
    public ResponseEntity<Void> checkHandleValid() {
        return ResponseEntity.ok().build();
    }

    @Operation(summary = "회원 가입", description = "비회원 -> 준회원 가입 API 입니다. OAuth 토큰이 필요합니다.")
    @PostMapping("/signup")
    public ResponseEntity<Void> signup(@RequestBody SignupRequest request) {
        authService.signup(request);
        return ResponseEntity.ok().build();
    }

    @Operation(summary = "내 인증 정보", description = "로그인한 사용자 ID, 권한 정보를 받아옵니다. 렌더링에 사용됩니다.")
    @GetMapping("/me")
    public ResponseEntity<MyInfoResponse> getMyInfo() {
        return ResponseEntity.ok(authService.getMyInfo());
    }

    @Operation(summary = "토큰 갱신", description = "AT, RT를 갱신합니다.")
    @PostMapping("/refresh")
    public ResponseEntity<Void> refreshJwtAndRotate(
            @CookieValue("refresh") Cookie refreshTokenCookie, HttpServletResponse response) {
        authService.refreshJwtAndRotate(refreshTokenCookie, response);
        return ResponseEntity.ok().build();
    }

    @Operation(summary = "로그아웃", description = "토큰을 만료시킵니다. 사용자는 로그아웃합니다.")
    @PostMapping("/refresh/logout")
    public ResponseEntity<Void> logout(
            @CookieValue("access") Cookie accessTokenCookie,
            @CookieValue("refresh") Cookie refreshTokenCookie,
            HttpServletResponse response) {
        authService.logout(accessTokenCookie, refreshTokenCookie, response);
        return ResponseEntity.ok().build();
    }
}
