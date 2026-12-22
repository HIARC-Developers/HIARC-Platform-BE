package com.hiarc.hiarc.global.security.oauth2;

import com.hiarc.hiarc.domain.member.domain.MemberV3;
import com.hiarc.hiarc.domain.semester.application.SemesterQueryService;
import com.hiarc.hiarc.domain.semester.dao.SemesterMemberV3Repository;
import com.hiarc.hiarc.domain.semester.domain.Semester;
import com.hiarc.hiarc.global.config.WebSecurityConfig;
import com.hiarc.hiarc.global.properties.OfficialAccountProperties;
import com.hiarc.hiarc.global.security.cookie.CookieProvider;
import com.hiarc.hiarc.global.security.jwt.JwtService;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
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
import org.springframework.util.StringUtils;
import org.springframework.web.util.UriComponents;
import org.springframework.web.util.UriComponentsBuilder;
import org.springframework.web.util.UriUtils;

@Slf4j
@Component
@RequiredArgsConstructor
public class CustomOAuth2SuccessHandler extends SimpleUrlAuthenticationSuccessHandler {

    /** 복귀 주소를 정하지 못할 때의 기본 오리진. 쿠키 발급 뒤라 예외를 던지면 사용자가 오류 화면에 갇히므로 폴백 처리 */
    private static final String DEFAULT_FRONTEND_ORIGIN = "https://hiarc-official.com";

    /** 프론트의 로그인 후처리 단일 진입점 */
    private static final String CALLBACK_PATH = "/oauth/callback";

    /** 복귀 경로 길이 상한. 쿠키 단계의 512자 제한에 대한 방어적 재확인 */
    private static final int MAX_REDIRECT_PATH_LENGTH = 512;

    private final JwtService jwtService;
    private final CookieProvider cookieProvider;
    private final SemesterQueryService semesterQueryService;
    private final SemesterMemberV3Repository semesterMemberV3Repository;
    private final CookieOAuth2AuthorizationRequestRepository authorizationRequestRepository;
    private final OfficialAccountProperties officialAccountProperties;

    @Override
    @Transactional(readOnly = true)
    public void onAuthenticationSuccess(
            HttpServletRequest request, HttpServletResponse response, Authentication authentication)
            throws IOException, ServletException {
        MemberPrincipal principal = (MemberPrincipal) authentication.getPrincipal();

        String accessToken = jwtService.createAccessToken(principal.getMember());
        String refreshToken = jwtService.createRefreshToken(principal.getMember());

        ResponseCookie accessTokenCookie = cookieProvider.generateAccessTokenCookie(accessToken);
        ResponseCookie refreshTokenCookie = cookieProvider.generateRefreshTokenCookie(refreshToken);

        response.addHeader(HttpHeaders.SET_COOKIE, accessTokenCookie.toString());
        response.addHeader(HttpHeaders.SET_COOKIE, refreshTokenCookie.toString());

        String targetUrl = determineTargetUrl(request, response, authentication);
        getRedirectStrategy().sendRedirect(request, response, targetUrl);

        clearAuthenticationAttributes(request);
    }

    @Override
    @Transactional(readOnly = true)
    protected String determineTargetUrl(
            HttpServletRequest request, HttpServletResponse response, Authentication authentication) {
        MemberPrincipal principal = (MemberPrincipal) authentication.getPrincipal();
        MemberV3 member = principal.getMember();

        TargetLocation target = resolveTarget(request);
        // 복귀 주소는 1회용이라 읽는 즉시 만료
        authorizationRequestRepository.expireTargetUrl(response);

        UriComponentsBuilder builder = UriComponentsBuilder.fromUriString(target.origin() + CALLBACK_PATH)
                .queryParam("needSignup", determineNeedSignup(principal))
                .queryParam("needEmailVerification", member.getEmailVerifiedAt() == null);

        // 프론트가 콜백 후처리 뒤 클라이언트 라우팅에 쓰는 값
        if (target.redirectPath() != null) {
            // UriComponentsBuilder#encode 는 '/'·'?' 를 남기고 딥링크의 '&' 에서 파라미터가 쪼개지므로 UriUtils#encode 사용.
            // 프론트는 decodeURIComponent 한 번으로 복원
            builder.queryParam("redirectPath", UriUtils.encode(target.redirectPath(), StandardCharsets.UTF_8));
        }

        return builder.build().toUriString();
    }

    @Transactional(readOnly = true)
    protected boolean determineNeedSignup(MemberPrincipal principal) {
        Semester currentRecruitingSemester =
                semesterQueryService.getCurrentRecruitingSemester().orElse(null);

        if (currentRecruitingSemester == null) {
            return false;
        }

        MemberV3 currentMember = principal.getMember();

        // 공식 계정은 가입 대상이 아니다. 로그인 직후 email 은 null 이므로 solved.ac 계정 번호로 판정한다.
        if (currentMember.isOfficialAccount(officialAccountProperties.solvedAcUserId())) {
            return false;
        }

        if (semesterMemberV3Repository
                .findBySemesterAndMember(currentRecruitingSemester, currentMember)
                .isPresent()) {
            return false;
        }

        return true;
    }

    /**
     * @param origin 허용목록을 통과한 {@code scheme://host[:port]}
     * @param redirectPath 로그인 전 보던 경로({@code /path?query}). 없거나 형식이 어긋나면 null
     */
    private record TargetLocation(String origin, String redirectPath) {}

    /**
     * 쿠키에 담아 둔 복귀 주소의 오리진과 경로를 따로 검증. 오리진이 허용목록 밖이면 기본 오리진으로 폴백하고 경로도 폐기.
     * 경로만 형식 위반이면 경로만 폐기. 어느 쪽이든 예외는 던지지 않음({@link #DEFAULT_FRONTEND_ORIGIN} 주석 참고)
     */
    private TargetLocation resolveTarget(HttpServletRequest request) {
        Optional<String> targetUrl = authorizationRequestRepository.loadTargetUrl(request);
        if (targetUrl.isEmpty()) {
            return new TargetLocation(DEFAULT_FRONTEND_ORIGIN, null);
        }

        UriComponents uri = parse(targetUrl.get());
        if (uri == null) {
            log.warn("target_url 파싱 실패라 기본 오리진으로 폴백합니다: {}", targetUrl.get());
            return new TargetLocation(DEFAULT_FRONTEND_ORIGIN, null);
        }

        String origin = toOrigin(uri);
        if (origin == null || !isAllowedOrigin(origin)) {
            log.warn("허용되지 않은 target_url 이라 기본 오리진으로 폴백합니다: {}", targetUrl.get());
            return new TargetLocation(DEFAULT_FRONTEND_ORIGIN, null);
        }

        return new TargetLocation(origin, toRedirectPath(uri));
    }

    private UriComponents parse(String targetUrl) {
        try {
            String candidate = targetUrl.contains("://") ? targetUrl : "https://" + targetUrl;
            return UriComponentsBuilder.fromUriString(candidate).build();
        } catch (IllegalArgumentException e) {
            return null;
        }
    }

    /**
     * {@code scheme://host[:port]} 만 추출. 경로를 섞어 비교하면 {@code https://evil.com/x.hiarc-official.com} 이
     * 와일드카드 패턴을 통과하므로, 허용목록 비교에 경로 사용 금지
     */
    private String toOrigin(UriComponents uri) {
        // 스킴 없는 "//evil.com/x" 의 host 는 null 이 아닌 빈 문자열이라 hasText 로 함께 차단
        if (!StringUtils.hasText(uri.getHost())) {
            return null;
        }
        String scheme = uri.getScheme() == null ? "https" : uri.getScheme();
        String origin = scheme + "://" + uri.getHost();
        return uri.getPort() == -1 ? origin : origin + ":" + uri.getPort();
    }

    /**
     * 경로+쿼리 추출과 형식 검증. 프론트 라우팅에서 오리진을 벗어나게 하는 {@code //}, 역슬래시(일부 브라우저가 {@code /} 로
     * 정규화), 인코딩된 슬래시(두 번 디코딩하면 {@code //evil.com} 으로 복원)를 거부
     */
    private String toRedirectPath(UriComponents uri) {
        String path = uri.getPath();
        if (path == null || path.isBlank() || "/".equals(path)) {
            return null;
        }
        // 앞의 두 조건은 현재 파서가 정규화하지만, 파싱 구현이 바뀔 때를 대비한 방어
        if (!path.startsWith("/") || path.startsWith("//") || path.contains("\\") || containsEncodedSlash(path)) {
            log.warn("복귀 경로 형식이 올바르지 않아 무시합니다: {}", path);
            return null;
        }

        String query = uri.getQuery();
        String redirectPath = (query == null || query.isBlank()) ? path : path + "?" + query;
        if (redirectPath.length() > MAX_REDIRECT_PATH_LENGTH) {
            log.warn("복귀 경로가 길이 상한({})을 넘어 무시합니다: {}자", MAX_REDIRECT_PATH_LENGTH, redirectPath.length());
            return null;
        }
        return redirectPath;
    }

    private boolean containsEncodedSlash(String path) {
        String lower = path.toLowerCase();
        return lower.contains("%2f") || lower.contains("%5c");
    }

    private boolean isAllowedOrigin(String origin) {
        return WebSecurityConfig.ALLOWED_FRONTEND_ORIGIN_PATTERNS.stream()
                .anyMatch(pattern -> PatternMatchUtils.simpleMatch(pattern, origin));
    }
}
