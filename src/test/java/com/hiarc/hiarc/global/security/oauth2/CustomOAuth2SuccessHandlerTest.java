package com.hiarc.hiarc.global.security.oauth2;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.verify;

import com.hiarc.hiarc.domain.member.domain.MemberV3;
import com.hiarc.hiarc.domain.semester.application.SemesterQueryService;
import com.hiarc.hiarc.domain.semester.dao.SemesterMemberV3Repository;
import com.hiarc.hiarc.domain.semester.domain.Semester;
import com.hiarc.hiarc.global.properties.OfficialAccountProperties;
import com.hiarc.hiarc.global.security.cookie.CookieProvider;
import com.hiarc.hiarc.global.security.jwt.JwtService;
import com.hiarc.hiarc.support.fixture.MemberFixture;
import com.hiarc.hiarc.support.fixture.SemesterFixture;
import jakarta.servlet.http.Cookie;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;
import org.springframework.http.HttpHeaders;
import org.springframework.http.ResponseCookie;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.test.util.ReflectionTestUtils;

/**
 * {@link CustomOAuth2SuccessHandler} 단위 테스트.
 *
 * <p>핵심은 두 가지다. ① 복귀 주소를 쿠키에서 읽어 허용목록으로 검증한다(열린 리다이렉트 차단). ② 공식 계정 판정이 email 이 아니라 BOJ 핸들로 이루어져 OIDC
 * 로그인 직후 email 이 null 이어도 NPE 가 나지 않는다.
 */
@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
class CustomOAuth2SuccessHandlerTest {

    @Mock
    private JwtService jwtService;

    @Mock
    private CookieProvider cookieProvider;

    @Mock
    private SemesterQueryService semesterQueryService;

    @Mock
    private SemesterMemberV3Repository semesterMemberV3Repository;

    @Mock
    private CookieOAuth2AuthorizationRequestRepository authorizationRequestRepository;

    private final OfficialAccountProperties officialAccountProperties =
            new OfficialAccountProperties(MemberFixture.OFFICIAL_SOLVEDAC_USER_ID);

    private CustomOAuth2SuccessHandler handler;

    @BeforeEach
    void setUp() {
        handler = new CustomOAuth2SuccessHandler(
                jwtService,
                cookieProvider,
                semesterQueryService,
                semesterMemberV3Repository,
                authorizationRequestRepository,
                officialAccountProperties);

        lenient().when(jwtService.createAccessToken(any())).thenReturn("at");
        lenient().when(jwtService.createRefreshToken(any())).thenReturn("rt");
        lenient()
                .when(cookieProvider.generateAccessTokenCookie(any()))
                .thenReturn(ResponseCookie.from("access", "at").build());
        lenient()
                .when(cookieProvider.generateRefreshTokenCookie(any()))
                .thenReturn(ResponseCookie.from("refresh", "rt").build());
        lenient().when(semesterQueryService.getCurrentRecruitingSemester()).thenReturn(Optional.empty());
    }

    /** principal 은 MemberPrincipal 계약만 만족하면 된다 — 구체 타입에 의존하지 않는다. */
    private Authentication authenticationOf(MemberV3 member) {
        MemberPrincipal principal = () -> member;
        return new UsernamePasswordAuthenticationToken(principal, null, java.util.List.of());
    }

    private String redirectFor(MemberV3 member, String targetUrlCookieValue) throws Exception {
        MockHttpServletRequest request = new MockHttpServletRequest();
        if (targetUrlCookieValue != null) {
            request.setCookies(new Cookie(
                    CookieOAuth2AuthorizationRequestRepository.TARGET_URL_COOKIE_NAME, targetUrlCookieValue));
            given(authorizationRequestRepository.loadTargetUrl(any())).willReturn(Optional.of(targetUrlCookieValue));
        } else {
            given(authorizationRequestRepository.loadTargetUrl(any())).willReturn(Optional.empty());
        }
        MockHttpServletResponse response = new MockHttpServletResponse();

        handler.onAuthenticationSuccess(request, response, authenticationOf(member));

        return response.getRedirectedUrl();
    }

    @Test
    @DisplayName("허용목록에 있는 오리진이면 그 오리진의 콜백으로 리다이렉트한다")
    void redirectsToAllowedOrigin() throws Exception {
        String redirect = redirectFor(MemberFixture.guest(1L), "https://hiarc-official.com");

        assertThat(redirect).startsWith("https://hiarc-official.com/oauth/callback");
    }

    @Test
    @DisplayName("와일드카드 서브도메인도 허용된다")
    void allowsWildcardSubdomain() throws Exception {
        String redirect = redirectFor(MemberFixture.guest(1L), "https://dev.hiarc-official.com");

        assertThat(redirect).startsWith("https://dev.hiarc-official.com/oauth/callback");
    }

    @Test
    @DisplayName("허용목록에 없는 오리진이면 기본 오리진으로 폴백한다")
    void fallsBackForDisallowedOrigin() throws Exception {
        String redirect = redirectFor(MemberFixture.guest(1L), "https://evil.example.com");

        assertThat(redirect).startsWith("https://hiarc-official.com/oauth/callback");
    }

    @Test
    @DisplayName("경로로 허용 도메인을 위장한 URL 도 폴백한다 (origin 만 비교)")
    void fallsBackForPathDisguisedOrigin() throws Exception {
        String redirect = redirectFor(MemberFixture.guest(1L), "https://evil.example.com/x.hiarc-official.com");

        assertThat(redirect).startsWith("https://hiarc-official.com/oauth/callback");
    }

    @Test
    @DisplayName("복귀 주소 쿠키가 없으면 기본 오리진을 쓴다")
    void fallsBackWhenCookieAbsent() throws Exception {
        String redirect = redirectFor(MemberFixture.guest(1L), null);

        assertThat(redirect).startsWith("https://hiarc-official.com/oauth/callback");
    }

    @Test
    @DisplayName("복귀 주소 쿠키는 소비 후 만료시킨다")
    void expiresTargetUrlCookieAfterUse() throws Exception {
        redirectFor(MemberFixture.guest(1L), "https://hiarc-official.com");

        verify(authorizationRequestRepository).expireTargetUrl(any());
    }

    @Test
    @DisplayName("이메일 미인증 회원은 needEmailVerification=true 로 알린다")
    void signalsEmailVerificationNeeded() throws Exception {
        MemberV3 unverified = MemberFixture.guest(1L);
        ReflectionTestUtils.setField(unverified, "emailVerifiedAt", null);

        String redirect = redirectFor(unverified, "https://hiarc-official.com");

        assertThat(redirect).contains("needEmailVerification=true");
    }

    @Test
    @DisplayName("이메일 인증을 마친 회원은 needEmailVerification=false")
    void signalsEmailVerificationDone() throws Exception {
        MemberV3 verified = MemberFixture.guest(1L); // 픽스처는 verifyEmail 로 조립된다

        String redirect = redirectFor(verified, "https://hiarc-official.com");

        assertThat(redirect).contains("needEmailVerification=false");
    }

    @Test
    @DisplayName("모집 중이어도 공식 계정은 needSignup=false — email 이 null 이어도 NPE 가 나지 않는다")
    void officialAccountNeedsNoSignupEvenWithNullEmail() throws Exception {
        MemberV3 official = MemberFixture.officialAdmin(1L);
        ReflectionTestUtils.setField(official, "email", null); // OIDC 로그인 직후 상태
        Semester recruiting = SemesterFixture.inProgress();
        given(semesterQueryService.getCurrentRecruitingSemester()).willReturn(Optional.of(recruiting));

        String redirect = redirectFor(official, "https://hiarc-official.com");

        assertThat(redirect).contains("needSignup=false");
    }

    @Test
    @DisplayName("모집 중이고 신청 이력이 없는 일반 회원은 needSignup=true")
    void ordinaryMemberNeedsSignup() throws Exception {
        MemberV3 guest = MemberFixture.guest(1L);
        given(semesterQueryService.getCurrentRecruitingSemester())
                .willReturn(Optional.of(SemesterFixture.inProgress()));
        given(semesterMemberV3Repository.findBySemesterAndMember(any(), any())).willReturn(Optional.empty());

        String redirect = redirectFor(guest, "https://hiarc-official.com");

        assertThat(redirect).contains("needSignup=true");
    }

    @Test
    @DisplayName("복귀 주소의 경로를 redirectPath 로 보존한다")
    void preservesDeepLinkPath() throws Exception {
        String redirect = redirectFor(MemberFixture.guest(1L), "https://hiarc-official.com/study/12");

        assertThat(redirect).startsWith("https://hiarc-official.com/oauth/callback");
        assertThat(redirect).contains("redirectPath=%2Fstudy%2F12");
    }

    @Test
    @DisplayName("경로의 쿼리도 함께 보존하며, '&' 가 있어도 파라미터가 쪼개지지 않는다")
    void preservesDeepLinkQuery() throws Exception {
        String redirect =
                redirectFor(MemberFixture.guest(1L), "https://hiarc-official.com/study/12?tab=board&sort=new");

        // '&' 가 인코딩되지 않으면 sort=new 가 별도 파라미터로 떨어져 나간다.
        assertThat(redirect).contains("redirectPath=%2Fstudy%2F12%3Ftab%3Dboard%26sort%3Dnew");
        assertThat(redirect).doesNotContain("&sort=new");
    }

    @Test
    @DisplayName("쿼리에 콤마가 들어가도 온전히 왕복한다 (쿠키 인코딩 회귀 방지)")
    void preservesCommaInQuery() throws Exception {
        String redirect = redirectFor(MemberFixture.guest(1L), "https://hiarc-official.com/study?tags=algo,ps");

        assertThat(redirect).contains("redirectPath=%2Fstudy%3Ftags%3Dalgo%2Cps");
    }

    @Test
    @DisplayName("오리진만 있으면 redirectPath 를 붙이지 않는다")
    void omitsRedirectPathWhenOriginOnly() throws Exception {
        assertThat(redirectFor(MemberFixture.guest(1L), "https://hiarc-official.com"))
                .doesNotContain("redirectPath");
        assertThat(redirectFor(MemberFixture.guest(1L), "https://hiarc-official.com/"))
                .doesNotContain("redirectPath");
    }

    @Test
    @DisplayName("이중 슬래시는 파서가 정규화해 같은 오리진의 경로로만 남는다 (protocol-relative 로 새지 않는다)")
    void doubleSlashNeverEscapesOrigin() throws Exception {
        String redirect = redirectFor(MemberFixture.guest(1L), "https://hiarc-official.com//evil.example.com");

        assertThat(redirect).startsWith("https://hiarc-official.com/oauth/callback");
        // %2F%2F 가 아니라 %2F 하나 — 프론트가 디코딩해도 "/evil.example.com" 이라 오리진을 벗어나지 못한다.
        assertThat(redirect).contains("redirectPath=%2Fevil.example.com");
        assertThat(redirect).doesNotContain("%2F%2Fevil");
    }

    @Test
    @DisplayName("퍼센트 인코딩된 슬래시가 섞인 경로는 버린다 (프론트가 두 번 디코딩하면 //evil.com 이 된다)")
    void rejectsEncodedSlashPath() throws Exception {
        String redirect = redirectFor(MemberFixture.guest(1L), "https://hiarc-official.com/%2F%2Fevil.example.com");

        assertThat(redirect).startsWith("https://hiarc-official.com/oauth/callback");
        assertThat(redirect).doesNotContain("redirectPath");
    }

    @Test
    @DisplayName("스킴 없는 //evil.com 은 오리진 판정에서 걸러 기본 오리진으로 폴백한다")
    void fallsBackForSchemeRelativeTargetUrl() throws Exception {
        String redirect = redirectFor(MemberFixture.guest(1L), "//evil.example.com/x");

        assertThat(redirect).startsWith("https://hiarc-official.com/oauth/callback");
        assertThat(redirect).doesNotContain("redirectPath");
    }

    @Test
    @DisplayName("역슬래시가 섞인 경로는 버린다 (브라우저가 '/' 로 정규화한다)")
    void rejectsBackslashPath() throws Exception {
        String redirect = redirectFor(MemberFixture.guest(1L), "https://hiarc-official.com/\\evil.example.com");

        assertThat(redirect).doesNotContain("redirectPath");
    }

    @Test
    @DisplayName("오리진이 허용목록 밖이면 경로도 함께 버린다")
    void dropsPathWhenOriginDisallowed() throws Exception {
        String redirect = redirectFor(MemberFixture.guest(1L), "https://evil.example.com/study/12");

        assertThat(redirect).startsWith("https://hiarc-official.com/oauth/callback");
        assertThat(redirect).doesNotContain("redirectPath");
    }

    @Test
    @DisplayName("AT/RT 쿠키를 Set-Cookie 로 내려보낸다")
    void setsAuthCookies() throws Exception {
        MockHttpServletRequest request = new MockHttpServletRequest();
        MockHttpServletResponse response = new MockHttpServletResponse();
        given(authorizationRequestRepository.loadTargetUrl(any())).willReturn(Optional.empty());

        handler.onAuthenticationSuccess(request, response, authenticationOf(MemberFixture.guest(1L)));

        assertThat(response.getHeaders(HttpHeaders.SET_COOKIE)).hasSize(2);
    }
}
