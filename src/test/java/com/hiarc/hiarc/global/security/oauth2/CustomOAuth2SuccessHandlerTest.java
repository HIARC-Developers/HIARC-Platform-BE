package com.hiarc.hiarc.global.security.oauth2;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.verify;

import com.hiarc.hiarc.domain.member.domain.Member;
import com.hiarc.hiarc.domain.semester.application.SemesterQueryService;
import com.hiarc.hiarc.domain.semester.dao.SemesterMemberRepository;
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
    private SemesterMemberRepository semesterMemberRepository;

    @Mock
    private CookieOAuth2AuthorizationRequestRepository authorizationRequestRepository;

    private final OfficialAccountProperties officialAccountProperties =
            new OfficialAccountProperties(MemberFixture.OFFICIAL_ACCOUNT_BOJ_HANDLE);

    private CustomOAuth2SuccessHandler handler;

    @BeforeEach
    void setUp() {
        handler = new CustomOAuth2SuccessHandler(
                jwtService,
                cookieProvider,
                semesterQueryService,
                semesterMemberRepository,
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
    private Authentication authenticationOf(Member member) {
        MemberPrincipal principal = () -> member;
        return new UsernamePasswordAuthenticationToken(principal, null, java.util.List.of());
    }

    private String redirectFor(Member member, String targetUrlCookieValue) throws Exception {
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
        Member unverified = MemberFixture.guest(1L);
        ReflectionTestUtils.setField(unverified, "emailVerifiedAt", null);

        String redirect = redirectFor(unverified, "https://hiarc-official.com");

        assertThat(redirect).contains("needEmailVerification=true");
    }

    @Test
    @DisplayName("이메일 인증을 마친 회원은 needEmailVerification=false")
    void signalsEmailVerificationDone() throws Exception {
        Member verified = MemberFixture.guest(1L); // 픽스처는 verifyEmail 로 조립된다

        String redirect = redirectFor(verified, "https://hiarc-official.com");

        assertThat(redirect).contains("needEmailVerification=false");
    }

    @Test
    @DisplayName("모집 중이어도 공식 계정은 needSignup=false — email 이 null 이어도 NPE 가 나지 않는다")
    void officialAccountNeedsNoSignupEvenWithNullEmail() throws Exception {
        Member official = MemberFixture.officialAdmin(1L);
        ReflectionTestUtils.setField(official, "email", null); // OIDC 로그인 직후 상태
        Semester recruiting = SemesterFixture.inProgress();
        given(semesterQueryService.getCurrentRecruitingSemester()).willReturn(Optional.of(recruiting));

        String redirect = redirectFor(official, "https://hiarc-official.com");

        assertThat(redirect).contains("needSignup=false");
    }

    @Test
    @DisplayName("모집 중이고 신청 이력이 없는 일반 회원은 needSignup=true")
    void ordinaryMemberNeedsSignup() throws Exception {
        Member guest = MemberFixture.guest(1L);
        given(semesterQueryService.getCurrentRecruitingSemester())
                .willReturn(Optional.of(SemesterFixture.inProgress()));
        given(semesterMemberRepository.findBySemesterAndMember(any(), any())).willReturn(Optional.empty());

        String redirect = redirectFor(guest, "https://hiarc-official.com");

        assertThat(redirect).contains("needSignup=true");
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
