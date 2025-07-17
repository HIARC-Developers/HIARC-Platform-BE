package com.hiarc.hiarc.global.security;

// import com.hiarc.hiarc.domain.admin.entity.StudentRole;
import com.hiarc.hiarc.global.properties.JwtProperties;
import io.jsonwebtoken.*;
import io.jsonwebtoken.io.Decoders;
import io.jsonwebtoken.security.Keys;
import jakarta.servlet.http.HttpServletRequest;
import java.security.Key;
import java.util.Date;
import lombok.RequiredArgsConstructor;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.http.HttpHeaders;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor
public class JwtProvider {

    private final JwtProperties jwtProperties;
    private final RedisTemplate<String, String> redisTemplate;

    /*
        public String generateAccessToken(String handle, StudentRole role) {
            return Jwts.builder()
                    .setHeaderParam(Header.TYPE, Header.JWT_TYPE)
                    .setClaims(buildBaseClaims(jwtProperties.accessTokenExpTime()))
                    .claim("type", "access")
                    .setSubject(handle)
                    .claim("role", role.name())
                    .signWith(getSecretKey(), SignatureAlgorithm.HS256)
                    .compact();
        }
    */

    public String generateRefreshToken(String handle) {
        return Jwts.builder()
                .setHeaderParam(Header.TYPE, Header.JWT_TYPE)
                .setClaims(buildBaseClaims(jwtProperties.refreshTokenExpTime()))
                .claim("type", "refresh")
                .setSubject(handle)
                .signWith(getSecretKey(), SignatureAlgorithm.HS256)
                .compact();
    }

    // 예외처리 로직 수정 필요. Java 21에서 pattern matching 적용도 가능.
    public Claims validateToken(String token) {
        try {
            final Claims claims = parseToken(token);
            String tokenType = claims.get("type", String.class);
            if (tokenType.equals("access") || tokenType.equals("refresh")) {
                return claims;
            }
            throw new JwtException("Invalid token");
        } catch (RuntimeException e) {
            throw new JwtException("Invalid token", e);
        }
    }

    public String extractTokenFromHeader(HttpServletRequest request) {
        String bearerToken = request.getHeader(HttpHeaders.AUTHORIZATION);
        if (bearerToken != null && bearerToken.startsWith("Bearer ")) {
            return bearerToken.substring(7); // "Bearer ".length() == 7
        }
        return null;
    }

    private Claims parseToken(String token) {
        return Jwts.parserBuilder()
                .setSigningKey(getSecretKey()) // 서명 검증 위해 비밀 키 설정
                .build()
                .parseClaimsJws(token) // 서명 검증 포함
                .getBody();
    }

    private Claims buildBaseClaims(Long expTime) {
        final Date now = new Date();
        final Date expiration = new Date(now.getTime() + expTime * 1000);

        return Jwts.claims().setIssuer("HI-ARC").setIssuedAt(now).setExpiration(expiration);
    }

    private Key getSecretKey() {
        return Keys.hmacShaKeyFor(Decoders.BASE64.decode(jwtProperties.secretKey()));
    }
}
