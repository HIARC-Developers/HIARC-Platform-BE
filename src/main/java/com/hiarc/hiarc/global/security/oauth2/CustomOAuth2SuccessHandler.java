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

    /**
     * 복귀 주소를 결정하지 못했을 때 쓰는 오리진.
     *
     * <p>이 시점에는 AT/RT 쿠키가 이미 발급된 뒤라 예외를 던지면 사용자는 "로그인은 됐지만 아무 데도 못 가는" 오류 화면에 갇힌다. 리다이렉트 대상은 어차피 허용목록
     * 안으로 제한되므로 열린 리다이렉트 위험 없이 폴백하는 편이 낫다 — 대신 warn 을 남겨 오설정을 추적한다.
     */
    private static final String DEFAULT_FRONTEND_ORIGIN = "https://hiarc-official.com";

    /** 프론트가 로그인 후처리를 수행하는 단일 진입점. 딥링크 복귀는 여기서 클라이언트 라우팅으로 이어진다. */
    private static final String CALLBACK_PATH = "/oauth/callback";

    /** 복귀 경로 상한. 쿠키 단계에서 이미 원문을 512 자로 제한하므로 여기서는 방어적 재확인이다. */
    private static final int MAX_REDIRECT_PATH_LENGTH = 512;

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

        TargetLocation target = resolveTarget(request);
        // 복귀 주소는 1회용이다 — 소비 즉시 만료시킨다.
        authorizationRequestRepository.expireTargetUrl(response);

        UriComponentsBuilder builder = UriComponentsBuilder.fromUriString(target.origin() + CALLBACK_PATH)
                .queryParam("needSignup", determineNeedSignup(principal))
                .queryParam("needEmailVerification", member.getEmailVerifiedAt() == null);

        // 프론트는 콜백 후처리를 마친 뒤 이 값으로 클라이언트 라우팅한다.
        if (target.redirectPath() != null) {
            // UriComponentsBuilder#encode 로는 부족하다 — '/' 와 '?' 는 query 컴포넌트에서 합법이라 그대로 남고,
            // 딥링크 쿼리에 '&' 가 있으면 파라미터가 쪼개진다. UriUtils#encode 는 unreserved 를 제외한 전부를
            // 퍼센트 인코딩하므로(= JS encodeURIComponent) 프론트에서 decodeURIComponent 한 번으로 복원된다.
            builder.queryParam("redirectPath", UriUtils.encode(target.redirectPath(), StandardCharsets.UTF_8));
        }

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

        // 공식 계정은 가입 대상이 아니다. OIDC 로그인 직후 email 은 null 이므로 핸들로 판정한다.
        if (officialAccountProperties.matches(currentMember.getLinearSolveHandle())) {
            return false;
        }

        if (semesterMemberRepository
                .findBySemesterAndMember(currentRecruitingSemester, currentMember)
                .isPresent()) {
            return false; // 이미 신청 기록이 존재할경우 false
        }

        return true;
    }

    /**
     * 복귀 위치.
     *
     * @param origin 허용목록을 통과한 {@code scheme://host[:port]}
     * @param redirectPath 로그인 전 보던 경로({@code /path?query}). 없거나 형식이 어긋나면 null
     */
    private record TargetLocation(String origin, String redirectPath) {}

    /**
     * 인가 요청 시 쿠키에 담아 둔 복귀 주소를 꺼내 오리진과 경로를 <b>따로</b> 검증한다.
     *
     * <p>폴백은 단계별이다 — 오리진이 허용목록 밖이면 기본 오리진으로 떨어지며 경로도 버리고, 경로만 형식 위반이면 오리진은 살린 채 경로만 버린다. 어느 쪽이든 예외를 던지지
     * 않는다({@link #DEFAULT_FRONTEND_ORIGIN} 주석 참고).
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
     * {@code scheme://host[:port]} 만 남긴다.
     *
     * <p>경로를 남기면 {@code https://evil.com/x.hiarc-official.com} 같은 문자열이 와일드카드 패턴에 걸려 허용목록을 우회할 수 있다. 이는
     * <b>오리진 판정에 경로를 섞었을 때</b> 생기는 위험이므로, 경로 자체는 {@link #toRedirectPath(UriComponents)} 가 별도 필드로만 다룬다 —
     * 허용목록 비교 문자열에는 절대 들어가지 않는다.
     */
    private String toOrigin(UriComponents uri) {
        // 스킴 없는 "//evil.com/x" 같은 입력은 host 가 null 이 아니라 빈 문자열로 파싱된다 — hasText 로 함께 막는다.
        if (!StringUtils.hasText(uri.getHost())) {
            return null;
        }
        String scheme = uri.getScheme() == null ? "https" : uri.getScheme();
        String origin = scheme + "://" + uri.getHost();
        return uri.getPort() == -1 ? origin : origin + ":" + uri.getPort();
    }

    /**
     * 파싱된 복귀 주소에서 경로+쿼리만 뽑아 형식을 검증한다.
     *
     * <p>host 는 이미 분리된 뒤라 여기 남은 값은 오리진에 영향을 주지 않는다. 그래도 프론트가 이 값을 그대로 라우팅에 쓰므로, 오리진을 벗어나게 만드는 형태는 막는다 —
     * {@code //evil.com} 은 protocol-relative URL 로 해석되고, 역슬래시는 일부 브라우저가 {@code /} 로 정규화한다. fragment 는 서버에 도달하지
     * 않으므로 대상이 아니다.
     *
     * <p>퍼센트 인코딩된 슬래시({@code %2F}·{@code %5C})도 막는다. 파서는 이들을 정규화하지 않고 그대로 통과시키므로, 프론트가 규약대로 {@code
     * decodeURIComponent} 를 한 번만 하면 안전하지만 두 번 하면 {@code //evil.com} 으로 되살아난다. 정상 딥링크에는 등장할 일이 없는 형태라 막는 비용이 없다.
     */
    private String toRedirectPath(UriComponents uri) {
        String path = uri.getPath();
        if (path == null || path.isBlank() || "/".equals(path)) {
            return null;
        }
        // 앞의 두 조건은 현재 파서가 정규화해 주지만, 파싱 구현이 바뀌어도 계약이 유지되도록 남겨 둔다.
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
