package com.hiarc.hiarc.global.redis;

import com.hiarc.hiarc.domain.member.domain.MemberV3;
import com.hiarc.hiarc.global.properties.JwtProperties;
import java.time.Duration;
import java.util.Optional;
import lombok.RequiredArgsConstructor;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.stereotype.Service;

/**
 * 회원별 리프레시 토큰. 키는 회원 번호 그대로다. {@code member_v3} 번호는 1,000,000 부터라 전환 전 회원의 남은 키와 겹치지 않고, 남은 키는
 * TTL 로 사라진다.
 */
@Service
@RequiredArgsConstructor
public class RefreshTokenRedisService {

    private final RedisTemplate<String, String> refreshTokenRedisTemplate;
    private final JwtProperties jwtProperties;

    public void saveRefreshToken(MemberV3 member, String refreshToken) {
        refreshTokenRedisTemplate
                .opsForValue()
                .set(
                        String.valueOf(member.getId()),
                        refreshToken,
                        Duration.ofSeconds(jwtProperties.refreshTokenExpSeconds()));
    }

    public Optional<String> getRefreshToken(MemberV3 member) {
        return Optional.ofNullable(refreshTokenRedisTemplate.opsForValue().get(String.valueOf(member.getId())));
    }

    public void deleteRefreshToken(MemberV3 member) {
        refreshTokenRedisTemplate.delete(String.valueOf(member.getId()));
    }
}
