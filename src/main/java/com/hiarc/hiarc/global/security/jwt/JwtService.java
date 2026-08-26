package com.hiarc.hiarc.global.security.jwt;

import com.hiarc.hiarc.domain.member.domain.Member;
import com.hiarc.hiarc.global.common.apiPayload.code.status.ErrorStatus;
import com.hiarc.hiarc.global.common.exception.GeneralException;
import com.hiarc.hiarc.global.redis.RefreshTokenRedisService;
import io.jsonwebtoken.Claims;
import io.jsonwebtoken.ExpiredJwtException;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

@Service
@RequiredArgsConstructor
public class JwtService {

    private final JwtProvider jwtProvider;
    private final RefreshTokenRedisService refreshTokenRedisService;

    public String createAccessToken(Member member) {
        return jwtProvider.generateAccessToken(member);
    }

    public String createRefreshToken(Member member) {
        String refreshToken = jwtProvider.generateRefreshToken(member);
        refreshTokenRedisService.saveRefreshToken(member, refreshToken);
        return refreshToken;
    }

    // access 토큰 파싱은 JwtAuthenticationFilter가 담당한다 — 여기서는 재발급/로그아웃용 refresh 토큰만 다룬다.
    public Claims getClaimsFromRefreshToken(String token) {
        try {
            final Claims claims = jwtProvider.parseToken(token);
            if (!"refresh".equals(claims.get("type", String.class))) {
                throw new GeneralException(ErrorStatus.INVALID_REFRESH_TOKEN);
            }
            return claims;
        } catch (ExpiredJwtException e) {
            throw new GeneralException(ErrorStatus.EXPIRED_REFRESH_TOKEN);
        } catch (GeneralException e) {
            throw e;
        } catch (RuntimeException e) {
            throw new GeneralException(ErrorStatus.INVALID_REFRESH_TOKEN);
        }
    }

    // 따로 validateToken으로 예외 처리 책임 분리
    public boolean isRefreshTokenValid(Member member, String refreshToken) {
        return refreshTokenRedisService
                .getRefreshToken(member)
                .map(redisRefreshToken -> redisRefreshToken.equals(refreshToken))
                .orElse(false);
    }

    public void deleteRefreshTokenFromRedis(Member member) {
        refreshTokenRedisService.deleteRefreshToken(member);
    }
}
