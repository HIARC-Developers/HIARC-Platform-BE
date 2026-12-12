package com.hiarc.hiarc.global.security.jwt;

// import com.hiarc.hiarc.domain.admin.entity.StudentRole;
import com.hiarc.hiarc.domain.member.domain.MemberV3;
import com.hiarc.hiarc.global.properties.JwtProperties;
import io.jsonwebtoken.Claims;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.io.Decoders;
import io.jsonwebtoken.security.Keys;
import java.util.Date;
import javax.crypto.SecretKey;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor
public class JwtProvider {

    /**
     * subject 가 어느 회원 테이블의 번호인지 적는 클레임. #196 부터 subject 는 {@code member_v3_id} 다.
     *
     * <p>서명 키는 전환 전과 같아서 전환 전 토큰도 서명 검증을 통과한다. 그 subject 는 구 {@code member} 번호라 1,000,000 부터 시작하는 새 회원
     * 번호와 겹치지 않지만, 필터는 역할 클레임을 DB 를 다시 보지 않고 쓴다. 그래서 이 클레임이 없는 토큰은 access·refresh 모두 받지 않는다.
     */
    static final String MEMBER_TABLE_CLAIM = "memberTable";

    static final String MEMBER_TABLE = "member_v3";

    private final JwtProperties jwtProperties;

    /** {@link #MEMBER_TABLE_CLAIM} 이 {@code member_v3} 인 토큰, 곧 #196 이후 발급한 토큰인지 본다. */
    public static boolean isMemberV3Token(Claims claims) {
        return MEMBER_TABLE.equals(claims.get(MEMBER_TABLE_CLAIM, String.class));
    }

    // subject 는 member_v3_id 다(#196). Study별 권한은 그 안에서 검증합니다.
    public String generateAccessToken(MemberV3 member) {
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
                .claim(MEMBER_TABLE_CLAIM, MEMBER_TABLE)
                // 핸들은 다른 회원에게 넘어가 비어 있을 수 있다. 값이 null 이면 jjwt 가 클레임을 빼고 보낸다.
                .claim("handle", member.getHandle())
                // 역할은 name() 으로 명시 변환한다. enum 객체를 그대로 넘기면 클레임 표현이
                // jjwt 의 JSON 직렬화 구현(jackson/gson)에 따라 달라질 수 있다.
                .claim("memberRole", nameOf(member.getMemberRole()))
                .claim("adminRole", nameOf(member.getAdminRole()))
                .signWith(getSecretKey(), Jwts.SIG.HS256)
                .compact();
    }

    public String generateRefreshToken(MemberV3 member) {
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
                .claim(MEMBER_TABLE_CLAIM, MEMBER_TABLE)
                .signWith(getSecretKey(), Jwts.SIG.HS256)
                .compact();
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
