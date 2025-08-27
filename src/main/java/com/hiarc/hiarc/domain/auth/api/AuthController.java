package com.hiarc.hiarc.domain.auth.api;

import com.hiarc.hiarc.domain.auth.application.AuthService;
import com.hiarc.hiarc.domain.auth.dto.request.BojHandleValidationRequest;
import com.hiarc.hiarc.domain.auth.dto.request.SignupRequest;
import com.hiarc.hiarc.domain.auth.dto.response.BojHandleValidationResponse;
import com.hiarc.hiarc.domain.auth.dto.response.MyInfoResponse;
import com.hiarc.hiarc.domain.recruitment.dto.response.RecruitmentApplyResponse;
import com.hiarc.hiarc.global.properties.CookieProperties;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.http.Cookie;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

@Tag(name = "회원 가입 및 인증 정보", description = "인증 토큰 관련 API")
@RestController
@RequestMapping("/auth")
@RequiredArgsConstructor
public class AuthController {

    private final AuthService authService;
    private final CookieProperties cookieProperties;

    // GUEST
    @Operation(summary = "Boj Handle 유효성 검사", description = "가입 시에 핸들이 중복되거나 존재하는지 검증합니다.")
    @PostMapping("/valid-handle")
    public ResponseEntity<BojHandleValidationResponse> validateHandle(BojHandleValidationRequest request) {
        return ResponseEntity.ok(authService.validateHandle(request));
    }

    // GUEST
    @Operation(summary = "회원 가입", description = "비회원 -> 준회원 가입 API 입니다. OAuth 토큰이 필요합니다.")
    @PostMapping("/signup")
    public ResponseEntity<RecruitmentApplyResponse> signup(@RequestBody @Valid SignupRequest request) {
        return ResponseEntity.ok(authService.signup(request));
    }

    // GUEST
    @Operation(summary = "내 인증 정보", description = "로그인한 사용자 ID, 권한 정보를 받아옵니다. 렌더링에 사용됩니다.")
    @GetMapping("/me")
    public ResponseEntity<MyInfoResponse> getMyInfo() {
        return ResponseEntity.ok(authService.getMyInfo());
    }

    // GUEST
    @Operation(summary = "토큰 갱신", description = "AT, RT를 갱신합니다.")
    @PostMapping("/refresh")
    public ResponseEntity<Void> refreshJwtAndRotate(HttpServletRequest request, HttpServletResponse response) {
        Cookie refreshTokenCookie = getCookieByName(request, cookieProperties.refreshCookieName());
        authService.refreshJwtAndRotate(refreshTokenCookie, response);
        return ResponseEntity.ok().build();
    }

    // GUEST
    @Operation(summary = "로그아웃", description = "토큰을 만료시킵니다. 사용자는 로그아웃합니다.")
    @PostMapping("/refresh/logout")
    public ResponseEntity<Void> logout(HttpServletRequest request, HttpServletResponse response) {
        Cookie refreshTokenCookie = getCookieByName(request, cookieProperties.refreshCookieName());
        authService.logout(refreshTokenCookie, response);
        return ResponseEntity.ok().build();
    }

    private Cookie getCookieByName(HttpServletRequest request, String cookieName) {
        if (request.getCookies() != null) {
            for (Cookie cookie : request.getCookies()) {
                if (cookieName.equals(cookie.getName())) {
                    return cookie;
                }
            }
        }
        return null;
    }
}
