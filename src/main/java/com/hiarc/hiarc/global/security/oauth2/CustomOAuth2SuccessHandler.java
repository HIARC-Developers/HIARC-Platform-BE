package com.hiarc.hiarc.global.security.oauth2;

import com.hiarc.hiarc.domain.member.domain.Member;
import com.hiarc.hiarc.domain.semester.application.SemesterQueryService;
import com.hiarc.hiarc.domain.semester.dao.SemesterMemberRepository;
import com.hiarc.hiarc.domain.semester.domain.Semester;
import com.hiarc.hiarc.global.config.WebSecurityConfig;
import com.hiarc.hiarc.global.properties.OfficialAccountProperties;
import com.hiarc.hiarc.global.security.cookie.CookieProvider;
import com.hiarc.hiarc.global.security.jwt.JwtService;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.util.Optional;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpHeaders;
import org.springframework.http.ResponseCookie;
import org.springframework.security.core.Authentication;
import org.springframework.security.web.authentication.SimpleUrlAuthenticationSuccessHandler;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.PatternMatchUtils;
import org.springframework.web.util.UriComponents;
import org.springframework.web.util.UriComponentsBuilder;

@Slf4j
@Component
@RequiredArgsConstructor
public class CustomOAuth2SuccessHandler extends SimpleUrlAuthenticationSuccessHandler {

    /**
     * 복귀 주소를 결정하지 못했을 때 쓰는 오리진.
     *
     * <p>이 시점에는 AT/RT 쿠키가 이미 발급된 뒤라 예외를 던지면 사용자는 "로그인은 됐지만 아무 데도 못 가는" 오류 화면에 갇힌다. 리다이렉트 대상은 어차피 허용목록
     * 안으로 제한되므로 열린 리다이렉트 위험 없이 폴백하는 편이 낫다 — 대신 warn 을 남겨 오설정을 추적한다.
     */
    private static final String DEFAULT_FRONTEND_ORIGIN = "https://hiarc-official.com";

    private final JwtService jwtService;
    private final CookieProvider cookieProvider;
    private final SemesterQueryService semesterQueryService;
    private final SemesterMemberRepository semesterMemberRepository;
    private final CookieOAuth2AuthorizationRequestRepository authorizationRequestRepository;
    private final OfficialAccountProperties officialAccountProperties;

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
        Member member = principal.getMember();

        String origin = resolveFrontendOrigin(request);
        // 복귀 주소는 1회용이다 — 소비 즉시 만료시킨다.
        authorizationRequestRepository.expireTargetUrl(response);

        return UriComponentsBuilder.fromUriString(origin + "/oauth/callback")
                .queryParam("needSignup", determineNeedSignup(principal))
                .queryParam("needEmailVerification", member.getEmailVerifiedAt() == null)
                .build()
                .toUriString();
    }

    @Transactional(readOnly = true)
    protected boolean determineNeedSignup(MemberPrincipal principal) {
        Semester currentRecruitingSemester =
                semesterQueryService.getCurrentRecruitingSemester().orElse(null);

        if (currentRecruitingSemester == null) {
            return false; // 모집중이 아닐경우 false
        }

        Member currentMember = principal.getMember();

        // 공식 계정은 가입 대상이 아니다. OIDC 로그인 직후 email 은 null 이므로 핸들로 판정한다.
        if (officialAccountProperties.matches(currentMember.getBojHandle())) {
            return false;
        }

        if (semesterMemberRepository
                .findBySemesterAndMember(currentRecruitingSemester, currentMember)
                .isPresent()) {
            return false; // 이미 신청 기록이 존재할경우 false
        }

        return true;
    }

    /** 인가 요청 시 쿠키에 담아 둔 복귀 주소를 꺼내 허용목록으로 검증한다. */
    private String resolveFrontendOrigin(HttpServletRequest request) {
        Optional<String> targetUrl = authorizationRequestRepository.loadTargetUrl(request);
        if (targetUrl.isEmpty()) {
            return DEFAULT_FRONTEND_ORIGIN;
        }

        String origin = toOrigin(targetUrl.get());
        if (origin == null || !isAllowedOrigin(origin)) {
            log.warn("허용되지 않은 target_url 이라 기본 오리진으로 폴백합니다: {}", targetUrl.get());
            return DEFAULT_FRONTEND_ORIGIN;
        }
        return origin;
    }

    /**
     * {@code scheme://host[:port]} 만 남긴다.
     *
     * <p>경로를 남기면 {@code https://evil.com/x.hiarc-official.com} 같은 문자열이 와일드카드 패턴에 걸려 허용목록을 우회할 수 있다.
     */
    private String toOrigin(String targetUrl) {
        try {
            String candidate = targetUrl.contains("://") ? targetUrl : "https://" + targetUrl;
            UriComponents uri = UriComponentsBuilder.fromUriString(candidate).build();
            if (uri.getHost() == null) {
                return null;
            }
            String scheme = uri.getScheme() == null ? "https" : uri.getScheme();
            String origin = scheme + "://" + uri.getHost();
            return uri.getPort() == -1 ? origin : origin + ":" + uri.getPort();
        } catch (IllegalArgumentException e) {
            log.warn("target_url 파싱 실패: {}", targetUrl);
            return null;
        }
    }

    private boolean isAllowedOrigin(String origin) {
        return WebSecurityConfig.ALLOWED_FRONTEND_ORIGIN_PATTERNS.stream()
                .anyMatch(pattern -> PatternMatchUtils.simpleMatch(pattern, origin));
    }
}
