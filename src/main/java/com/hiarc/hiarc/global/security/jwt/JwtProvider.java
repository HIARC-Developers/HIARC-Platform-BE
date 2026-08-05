package com.hiarc.hiarc.global.security.jwt;

// import com.hiarc.hiarc.domain.admin.entity.StudentRole;
import com.hiarc.hiarc.domain.member.domain.Member;
import com.hiarc.hiarc.global.properties.JwtProperties;
import io.jsonwebtoken.Claims;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.io.Decoders;
import io.jsonwebtoken.security.Keys;
import jakarta.servlet.http.HttpServletRequest;
import java.util.Date;
import javax.crypto.SecretKey;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpHeaders;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor
public class JwtProvider {

    private final JwtProperties jwtProperties;

    // Member는 변경되어서는 안됨. dto 고려.
    // Study별 권한은 그 안에서 검증합니다.
    public String generateAccessToken(Member member) {
        final Date now = new Date();
        final Date expiration = new Date(now.getTime() + jwtProperties.accessTokenExpSeconds() * 1000);

        return Jwts.builder()
                .header()
                .type("JWT")
                .and()
                .issuer("HI-ARC")
                .subject(member.getId().toString())
                .issuedAt(now)
                .expiration(expiration)
                .claim("type", "access")
                .claim("handle", member.getBojHandle()) // handle 추가
                // 역할은 name() 으로 명시 변환한다. enum 객체를 그대로 넘기면 클레임 표현이
                // jjwt 의 JSON 직렬화 구현(jackson/gson)에 따라 달라질 수 있다.
                .claim("memberRole", nameOf(member.getMemberRole()))
                .claim("adminRole", nameOf(member.getAdminRole()))
                .signWith(getSecretKey(), Jwts.SIG.HS256)
                .compact();
    }

    public String generateRefreshToken(Member member) {
        final Date now = new Date();
        final Date expiration = new Date(now.getTime() + jwtProperties.refreshTokenExpSeconds() * 1000);

        return Jwts.builder()
                .header()
                .type("JWT")
                .and()
                .issuer("HI-ARC")
                .subject(member.getId().toString())
                .issuedAt(now)
                .expiration(expiration)
                .claim("type", "refresh")
                .signWith(getSecretKey(), Jwts.SIG.HS256)
                .compact();
    }

    public String extractTokenFromHeader(HttpServletRequest request) {
        String bearerToken = request.getHeader(HttpHeaders.AUTHORIZATION);
        if (bearerToken != null && bearerToken.startsWith("Bearer ")) {
            return bearerToken.substring(7); // "Bearer ".length() == 7
        }
        return null;
    }

    public Claims parseToken(String token) {
        return Jwts.parser()
                .verifyWith(getSecretKey()) // 서명 검증 위해 비밀 키 설정
                .build()
                .parseSignedClaims(token) // 서명 검증 포함
                .getPayload();
    }

    private SecretKey getSecretKey() {
        return Keys.hmacShaKeyFor(Decoders.BASE64.decode(jwtProperties.secretKey()));
    }

    private static String nameOf(Enum<?> value) {
        return value == null ? null : value.name();
    }
}
