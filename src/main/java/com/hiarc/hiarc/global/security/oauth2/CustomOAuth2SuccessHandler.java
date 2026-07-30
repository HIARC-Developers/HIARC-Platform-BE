package com.hiarc.hiarc.global.security.oauth2;

import com.hiarc.hiarc.domain.member.application.MemberService;
import com.hiarc.hiarc.domain.member.domain.Member;
import com.hiarc.hiarc.domain.semester.application.SemesterQueryService;
import com.hiarc.hiarc.domain.semester.dao.SemesterMemberRepository;
import com.hiarc.hiarc.domain.semester.domain.Semester;
import com.hiarc.hiarc.global.properties.JwtProperties;
import com.hiarc.hiarc.global.security.cookie.CookieProvider;
import com.hiarc.hiarc.global.security.jwt.JwtService;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpHeaders;
import org.springframework.http.ResponseCookie;
import org.springframework.security.core.Authentication;
import org.springframework.security.web.authentication.SimpleUrlAuthenticationSuccessHandler;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.util.UriComponentsBuilder;

@Slf4j
@Component
@RequiredArgsConstructor
public class CustomOAuth2SuccessHandler extends SimpleUrlAuthenticationSuccessHandler {

    private final JwtProperties jwtProperties;
    private final JwtService jwtService;
    private final CookieProvider cookieProvider;
    private final MemberService memberService;
    private final SemesterQueryService semesterQueryService;
    private final SemesterMemberRepository semesterMemberRepository;

    @Override
    @Transactional(readOnly = true)
    public void onAuthenticationSuccess(
            HttpServletRequest request, HttpServletResponse response, Authentication authentication)
            throws IOException, ServletException {
        // 구체 타입이 아니라 MemberPrincipal 로 좁혀 캐스팅한다 — OAuth2/OIDC 어느 경로든 동일하게 동작해야 한다.
        MemberPrincipal principal = (MemberPrincipal) authentication.getPrincipal();

        // AT, RT 생성
        String accessToken = jwtService.createAccessToken(principal.getMember());
        String refreshToken = jwtService.createRefreshToken(principal.getMember());

        // AT, RT 쿠키 생성
        ResponseCookie accessTokenCookie = cookieProvider.generateAccessTokenCookie(accessToken);
        ResponseCookie refreshTokenCookie = cookieProvider.generateRefreshTokenCookie(refreshToken);

        // AT, RT set-cookie 설정
        response.addHeader(HttpHeaders.SET_COOKIE, accessTokenCookie.toString());
        response.addHeader(HttpHeaders.SET_COOKIE, refreshTokenCookie.toString());

        // Redirect URI 설정
        String targetUrl = determineTargetUrl(request, response, authentication);
        getRedirectStrategy().sendRedirect(request, response, targetUrl);

        // 인증 속성 제거
        clearAuthenticationAttributes(request);
    }

    @Override
    @Transactional(readOnly = true)
    protected String determineTargetUrl(
            HttpServletRequest request, HttpServletResponse response, Authentication authentication) {
        MemberPrincipal principal = (MemberPrincipal) authentication.getPrincipal();

        boolean needSignup = determineNeedSignup(principal);

        String targetUrl = request.getParameter("target_url");

        /*
                // OAuth2 redirect_uri에서 target_url 파라미터 추출
                String originalDomain = extractTargetUrlFromRequest(request);

                // 원본 도메인이 있으면 해당 도메인으로, 없으면 기본 도메인으로 리다이렉트
                String baseUrl = determineBaseUrl(originalDomain);
        */

        UriComponentsBuilder builder = UriComponentsBuilder.fromUriString("https://" + targetUrl + "/oauth/callback")
                .queryParam("needSignup", needSignup);

        return builder.build().toUriString();
    }

    @Transactional(readOnly = true)
    protected boolean determineNeedSignup(MemberPrincipal principal) {
        Semester currentRecruitingSemester =
                semesterQueryService.getCurrentRecruitingSemester().orElse(null);

        if (currentRecruitingSemester == null) {
            return false; // 모집중이 아닐경우 false
        }

        Member currentMember = principal.getMember();

        if (currentMember.getEmail().equals("hiarc.official@gmail.com")) {
            return false;
        }

        if (semesterMemberRepository
                .findBySemesterAndMember(currentRecruitingSemester, currentMember)
                .isPresent()) {
            return false; // 이미 신청 기록이 존재할경우 false
        }

        return true;
    }

    private String extractTargetUrlFromRequest(HttpServletRequest request) {
        String targetUrl = request.getParameter("target_url");

        if (targetUrl != null && !targetUrl.trim().isEmpty()) {
            // target_url이 전체 URL인 경우 도메인만 추출
            try {
                String domain =
                        UriComponentsBuilder.fromUriString(targetUrl).build().getHost();
                if (domain != null) {
                    return domain;
                }
            } catch (Exception e) {
                // target_url이 이미 도메인인 경우 그대로 사용
                return targetUrl;
            }
        }

        return null;
    }

    private String determineBaseUrl(String originalDomain) {
        if (originalDomain != null && !originalDomain.trim().isEmpty()) {
            // 원본 도메인이 있다면 해당 도메인 사용
            // HTTPS 프로토콜 사용 (보안상 권장)
            return "https://" + originalDomain;
        }

        // 원본 도메인이 없다면 기본 도메인 사용
        // TODO: prod에서 localhost 변경 필요
        return "https://localhost:3000";
    }
}
