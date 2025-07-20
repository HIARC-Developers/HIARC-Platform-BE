package com.hiarc.hiarc.global.security.oauth2;

import com.hiarc.hiarc.global.properties.JwtProperties;
import com.hiarc.hiarc.global.security.cookie.CookieProvider;
import com.hiarc.hiarc.global.security.jwt.JwtService;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpHeaders;
import org.springframework.http.ResponseCookie;
import org.springframework.security.core.Authentication;
import org.springframework.security.web.authentication.SimpleUrlAuthenticationSuccessHandler;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor
public class CustomOAuth2SuccessHandler extends SimpleUrlAuthenticationSuccessHandler {

    private final JwtProperties jwtProperties;
    private final JwtService jwtService;
    private final CookieProvider cookieProvider;

    @Override
    public void onAuthenticationSuccess(
            HttpServletRequest request, HttpServletResponse response, Authentication authentication)
            throws IOException, ServletException {
        CustomOAuth2User oAuth2User = (CustomOAuth2User) authentication.getPrincipal();

        // AT, RT 생성
        String accessToken = jwtService.createAccessToken(oAuth2User.getMember());
        String refreshToken = jwtService.createRefreshToken(oAuth2User.getMember());

        // AT, RT 쿠키 생성
        ResponseCookie accessTokenCookie = cookieProvider.generateAccessTokenCookie(accessToken);
        ResponseCookie refreshTokenCookie = cookieProvider.generateRefreshTokenCookie(refreshToken);

        // AT, RT set-cookie 설정
        response.addHeader(HttpHeaders.SET_COOKIE, accessTokenCookie.toString());
        response.addHeader(HttpHeaders.SET_COOKIE, refreshTokenCookie.toString());

        super.onAuthenticationSuccess(request, response, authentication);
    }

    // 필요하다면 MembershipStatus를 토대로 redirect-url 지정
    // FE 개발에 따라 변경 필요. (인증 성공 or 실패, 회원가입 필요 or 필요없음에 따라 redirect-uri 변경)
    @Override
    protected String determineTargetUrl(HttpServletRequest request, HttpServletResponse response) {
        return "http://localhost:3000";
    }
}
