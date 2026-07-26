package com.hiarc.hiarc.global.security.jwt;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import com.hiarc.hiarc.domain.common.role.AdminRole;
import com.hiarc.hiarc.domain.common.role.MemberRole;
import com.hiarc.hiarc.domain.member.domain.Member;
import com.hiarc.hiarc.global.properties.JwtProperties;
import io.jsonwebtoken.Claims;
import io.jsonwebtoken.JwtException;
import jakarta.servlet.http.HttpServletRequest;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpHeaders;

/**
 * {@link JwtProvider} 순수 단위 테스트.
 *
 * <p>{@link JwtProperties} 를 더미 Base64 시크릿(디코딩 시 32바이트 이상)으로 직접 생성해 스프링 컨텍스트 없이 토큰 생성/파싱 왕복을 검증한다.
 */
class JwtProviderTest {

    // 테스트 전용 더미 시크릿 (운영 값과 무관). Base64 디코딩 시 32바이트 이상.
    private static final JwtProperties PROPERTIES = new JwtProperties(
            "dGhpcy1pcy1hLWR1bW15LXNlY3JldC1rZXktZm9yLXRlc3Rpbmctb25seS0zMmJ5dGVzISE=", 3600L, 604800L);

    private final JwtProvider jwtProvider = new JwtProvider(PROPERTIES);

    private Member member() {
        return Member.builder()
                .id(1L)
                .bojHandle("tourist")
                .memberRole(MemberRole.REGULAR)
                .adminRole(AdminRole.NONE)
                .build();
    }

    @Nested
    @DisplayName("토큰 생성/파싱 왕복")
    class RoundTrip {

        @Test
        @DisplayName("access 토큰은 subject·type·handle 클레임을 담는다")
        void accessToken() {
            String token = jwtProvider.generateAccessToken(member());

            Claims claims = jwtProvider.parseToken(token);

            assertThat(claims.getSubject()).isEqualTo("1");
            assertThat(claims.get("type")).isEqualTo("access");
            assertThat(claims.get("handle")).isEqualTo("tourist");
            assertThat(claims.getIssuer()).isEqualTo("HI-ARC");
        }

        @Test
        @DisplayName("refresh 토큰은 type=refresh, subject를 담는다")
        void refreshToken() {
            String token = jwtProvider.generateRefreshToken(member());

            Claims claims = jwtProvider.parseToken(token);

            assertThat(claims.getSubject()).isEqualTo("1");
            assertThat(claims.get("type")).isEqualTo("refresh");
        }

        @Test
        @DisplayName("변조되거나 형식이 잘못된 토큰은 파싱 시 예외")
        void invalidToken_throws() {
            assertThatThrownBy(() -> jwtProvider.parseToken("not.a.valid.token"))
                    .isInstanceOf(JwtException.class);
        }
    }

    @Nested
    @DisplayName("extractTokenFromHeader()")
    class ExtractTokenFromHeader {

        @Test
        @DisplayName("Bearer 접두사를 제거한 토큰을 반환한다")
        void bearer() {
            HttpServletRequest request = mock(HttpServletRequest.class);
            when(request.getHeader(HttpHeaders.AUTHORIZATION)).thenReturn("Bearer abc.def.ghi");

            assertThat(jwtProvider.extractTokenFromHeader(request)).isEqualTo("abc.def.ghi");
        }

        @Test
        @DisplayName("Authorization 헤더가 없으면 null")
        void noHeader() {
            HttpServletRequest request = mock(HttpServletRequest.class);
            when(request.getHeader(HttpHeaders.AUTHORIZATION)).thenReturn(null);

            assertThat(jwtProvider.extractTokenFromHeader(request)).isNull();
        }

        @Test
        @DisplayName("Bearer 접두사가 없으면 null")
        void noBearerPrefix() {
            HttpServletRequest request = mock(HttpServletRequest.class);
            when(request.getHeader(HttpHeaders.AUTHORIZATION)).thenReturn("Basic abc");

            assertThat(jwtProvider.extractTokenFromHeader(request)).isNull();
        }
    }
}
