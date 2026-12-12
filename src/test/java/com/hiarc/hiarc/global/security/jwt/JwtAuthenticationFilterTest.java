package com.hiarc.hiarc.global.security.jwt;

import static org.assertj.core.api.Assertions.assertThat;

import com.hiarc.hiarc.global.common.apiPayload.code.status.ErrorStatus;
import com.hiarc.hiarc.global.properties.CookieProperties;
import com.hiarc.hiarc.global.properties.JwtProperties;
import com.hiarc.hiarc.global.security.cookie.CookieProvider;
import com.hiarc.hiarc.support.fixture.MemberFixture;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.io.Decoders;
import io.jsonwebtoken.security.Keys;
import jakarta.servlet.http.Cookie;
import java.util.Date;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockFilterChain;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;

/**
 * {@link JwtAuthenticationFilter} 순수 단위 테스트.
 *
 * <p>무효 토큰이어도 요청은 끊지 않되(조용한 통과) 실패 사유가 request attribute에 남는지, 유효 토큰만 SecurityContext에 실리는지 검증한다.
 */
class JwtAuthenticationFilterTest {

    // 테스트 전용 더미 시크릿 (운영 값과 무관). Base64 디코딩 시 32바이트 이상.
    private static final String SECRET = "dGhpcy1pcy1hLWR1bW15LXNlY3JldC1rZXktZm9yLXRlc3Rpbmctb25seS0zMmJ5dGVzISE=";
    private static final String OTHER_SECRET =
            "YW5vdGhlci1kdW1teS1zZWNyZXQta2V5LWZvci10ZXN0aW5nLW9ubHktMzJieXRlcyEhIQ==";
    private static final String ACCESS_COOKIE = "access";

    private static final JwtProperties PROPERTIES = new JwtProperties(SECRET, 3600L, 604800L);
    private static final CookieProperties COOKIE_PROPERTIES =
            new CookieProperties("localhost", ACCESS_COOKIE, "refresh");

    private final JwtProvider jwtProvider = new JwtProvider(PROPERTIES);
    private final JwtAuthenticationFilter filter = new JwtAuthenticationFilter(
            jwtProvider, new CookieProvider(COOKIE_PROPERTIES, PROPERTIES), COOKIE_PROPERTIES);

    @AfterEach
    void clearContext() {
        SecurityContextHolder.clearContext();
    }

    private MockHttpServletRequest requestWithToken(String token) {
        MockHttpServletRequest request = new MockHttpServletRequest();
        if (token != null) {
            request.setCookies(new Cookie(ACCESS_COOKIE, token));
        }
        return request;
    }

    private void doFilter(MockHttpServletRequest request) throws Exception {
        filter.doFilter(request, new MockHttpServletResponse(), new MockFilterChain());
    }

    @Test
    @DisplayName("유효한 access 토큰이면 SecurityContext에 인증을 싣고 실패 사유를 남기지 않는다")
    void validAccessToken_authenticates() throws Exception {
        String token = jwtProvider.generateAccessToken(MemberFixture.regular(1L, "tourist"));
        MockHttpServletRequest request = requestWithToken(token);

        doFilter(request);

        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        assertThat(authentication).isNotNull();
        assertThat(authentication.getName()).isEqualTo("1");
        assertThat(JwtAuthenticationFailure.resolve(request)).isEqualTo(ErrorStatus.JWT_TOKEN_MISSING);
    }

    @Test
    @DisplayName("토큰이 없으면 인증 없이 통과하고 실패 사유는 토큰 누락으로 해석된다")
    void missingToken_passesQuietly() throws Exception {
        MockHttpServletRequest request = requestWithToken(null);

        doFilter(request);

        assertThat(SecurityContextHolder.getContext().getAuthentication()).isNull();
        assertThat(JwtAuthenticationFailure.resolve(request)).isEqualTo(ErrorStatus.JWT_TOKEN_MISSING);
    }

    @Test
    @DisplayName("만료된 토큰이면 EXPIRED_ACCESS_TOKEN을 기록하고 통과한다")
    void expiredToken_recordsExpired() throws Exception {
        JwtProvider expiredProvider = new JwtProvider(new JwtProperties(SECRET, -60L, 604800L));
        String token = expiredProvider.generateAccessToken(MemberFixture.regular(1L, "tourist"));
        MockHttpServletRequest request = requestWithToken(token);

        doFilter(request);

        assertThat(SecurityContextHolder.getContext().getAuthentication()).isNull();
        assertThat(JwtAuthenticationFailure.resolve(request)).isEqualTo(ErrorStatus.EXPIRED_ACCESS_TOKEN);
    }

    @Test
    @DisplayName("형식이 잘못된 토큰이면 MALFORMED_JWT_TOKEN을 기록한다")
    void malformedToken_recordsMalformed() throws Exception {
        MockHttpServletRequest request = requestWithToken("not-a-jwt");

        doFilter(request);

        assertThat(SecurityContextHolder.getContext().getAuthentication()).isNull();
        assertThat(JwtAuthenticationFailure.resolve(request)).isEqualTo(ErrorStatus.MALFORMED_JWT_TOKEN);
    }

    @Test
    @DisplayName("다른 키로 서명된 토큰이면 JWT_SIGNATURE_EXCEPTION을 기록한다")
    void wrongSignature_recordsSignature() throws Exception {
        JwtProvider otherProvider = new JwtProvider(new JwtProperties(OTHER_SECRET, 3600L, 604800L));
        String token = otherProvider.generateAccessToken(MemberFixture.regular(1L, "tourist"));
        MockHttpServletRequest request = requestWithToken(token);

        doFilter(request);

        assertThat(SecurityContextHolder.getContext().getAuthentication()).isNull();
        assertThat(JwtAuthenticationFailure.resolve(request)).isEqualTo(ErrorStatus.JWT_SIGNATURE_EXCEPTION);
    }

    @Test
    @DisplayName("refresh 토큰을 access 쿠키에 실으면 인증되지 않고 INVALID_ACCESS_TOKEN을 기록한다")
    void refreshTokenInAccessCookie_rejected() throws Exception {
        String token = jwtProvider.generateRefreshToken(MemberFixture.regular(1L, "tourist"));
        MockHttpServletRequest request = requestWithToken(token);

        doFilter(request);

        assertThat(SecurityContextHolder.getContext().getAuthentication()).isNull();
        assertThat(JwtAuthenticationFailure.resolve(request)).isEqualTo(ErrorStatus.INVALID_ACCESS_TOKEN);
    }

    @Test
    @DisplayName("같은 키로 서명됐어도 전환 전(memberTable 클레임 없는) access 토큰이면 인증하지 않고 INVALID_ACCESS_TOKEN을 기록한다")
    void legacyMemberToken_rejected() throws Exception {
        // 전환 전 JwtProvider 가 만들던 모양: 구 member 번호와 ADMIN 역할, memberTable 클레임 없음
        Date now = new Date();
        String token = Jwts.builder()
                .issuer("HI-ARC")
                .subject("42")
                .issuedAt(now)
                .expiration(new Date(now.getTime() + 3_600_000L))
                .claim("type", "access")
                .claim("handle", "tourist")
                .claim("memberRole", "ADMIN")
                .claim("adminRole", "PRESIDENT")
                .signWith(Keys.hmacShaKeyFor(Decoders.BASE64.decode(SECRET)), Jwts.SIG.HS256)
                .compact();
        MockHttpServletRequest request = requestWithToken(token);

        doFilter(request);

        assertThat(SecurityContextHolder.getContext().getAuthentication()).isNull();
        assertThat(JwtAuthenticationFailure.resolve(request)).isEqualTo(ErrorStatus.INVALID_ACCESS_TOKEN);
    }
}
