package com.hiarc.hiarc.global.security.jwt;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;

import com.hiarc.hiarc.global.common.apiPayload.code.status.ErrorStatus;
import com.hiarc.hiarc.global.common.exception.GeneralException;
import com.hiarc.hiarc.global.properties.JwtProperties;
import com.hiarc.hiarc.global.redis.RefreshTokenRedisService;
import com.hiarc.hiarc.support.fixture.MemberFixture;
import io.jsonwebtoken.Claims;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.io.Decoders;
import io.jsonwebtoken.security.Keys;
import java.util.Date;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/** {@link JwtService#getClaimsFromRefreshToken} 단위 테스트 — refresh 전용 파싱과 예외 세분화를 검증한다. */
class JwtServiceTest {

    // 테스트 전용 더미 시크릿 (운영 값과 무관). Base64 디코딩 시 32바이트 이상.
    private static final String SECRET = "dGhpcy1pcy1hLWR1bW15LXNlY3JldC1rZXktZm9yLXRlc3Rpbmctb25seS0zMmJ5dGVzISE=";

    private final JwtProvider jwtProvider = new JwtProvider(new JwtProperties(SECRET, 3600L, 604800L));
    private final JwtService jwtService = new JwtService(jwtProvider, mock(RefreshTokenRedisService.class));

    @Test
    @DisplayName("유효한 refresh 토큰이면 클레임을 반환한다")
    void validRefreshToken_returnsClaims() {
        String token = jwtProvider.generateRefreshToken(MemberFixture.regular(1L, "tourist"));

        Claims claims = jwtService.getClaimsFromRefreshToken(token);

        assertThat(claims.getSubject()).isEqualTo("1");
    }

    @Test
    @DisplayName("만료된 refresh 토큰이면 EXPIRED_REFRESH_TOKEN")
    void expiredRefreshToken_throwsExpired() {
        JwtProvider expiredProvider = new JwtProvider(new JwtProperties(SECRET, 3600L, -60L));
        String token = expiredProvider.generateRefreshToken(MemberFixture.regular(1L, "tourist"));

        assertThatThrownBy(() -> jwtService.getClaimsFromRefreshToken(token))
                .isInstanceOf(GeneralException.class)
                .extracting(e -> ((GeneralException) e).getCode())
                .isEqualTo(ErrorStatus.EXPIRED_REFRESH_TOKEN);
    }

    @Test
    @DisplayName("access 토큰을 전달하면 INVALID_REFRESH_TOKEN")
    void accessToken_throwsInvalid() {
        String token = jwtProvider.generateAccessToken(MemberFixture.regular(1L, "tourist"));

        assertThatThrownBy(() -> jwtService.getClaimsFromRefreshToken(token))
                .isInstanceOf(GeneralException.class)
                .extracting(e -> ((GeneralException) e).getCode())
                .isEqualTo(ErrorStatus.INVALID_REFRESH_TOKEN);
    }

    @Test
    @DisplayName("변조된 토큰이면 INVALID_REFRESH_TOKEN")
    void malformedToken_throwsInvalid() {
        assertThatThrownBy(() -> jwtService.getClaimsFromRefreshToken("not-a-jwt"))
                .isInstanceOf(GeneralException.class)
                .extracting(e -> ((GeneralException) e).getCode())
                .isEqualTo(ErrorStatus.INVALID_REFRESH_TOKEN);
    }

    @Test
    @DisplayName("같은 키로 서명됐어도 전환 전(memberTable 클레임 없는) refresh 토큰이면 INVALID_REFRESH_TOKEN")
    void legacyMemberRefreshToken_throwsInvalid() {
        // 전환 전 JwtProvider 가 만들던 모양: 구 member 번호, memberTable 클레임 없음
        Date now = new Date();
        String token = Jwts.builder()
                .issuer("HI-ARC")
                .subject("42")
                .issuedAt(now)
                .expiration(new Date(now.getTime() + 604_800_000L))
                .claim("type", "refresh")
                .signWith(Keys.hmacShaKeyFor(Decoders.BASE64.decode(SECRET)), Jwts.SIG.HS256)
                .compact();

        assertThatThrownBy(() -> jwtService.getClaimsFromRefreshToken(token))
                .isInstanceOf(GeneralException.class)
                .extracting(e -> ((GeneralException) e).getCode())
                .isEqualTo(ErrorStatus.INVALID_REFRESH_TOKEN);
    }
}
