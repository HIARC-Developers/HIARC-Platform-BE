package com.hiarc.hiarc.global.config;

import lombok.RequiredArgsConstructor;
import org.springframework.boot.data.redis.autoconfigure.DataRedisProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.data.redis.connection.RedisConnectionFactory;
import org.springframework.data.redis.connection.lettuce.LettuceConnectionFactory;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.data.redis.serializer.StringRedisSerializer;

@Configuration
@RequiredArgsConstructor
public class RedisConfig {

    // Boot 4 에서 RedisProperties → DataRedisProperties 로 이름과 패키지가 함께 바뀌었다.
    private final DataRedisProperties redisProperties;

    @Bean
    public RedisConnectionFactory redisConnectionFactory() {
        return new LettuceConnectionFactory(redisProperties.getHost(), redisProperties.getPort());
    }

    // <String, String> 형으로, String 형인 RT만 저장합니다.
    // Object 타입 필요시 다르게 구현해야 합니다.
    @Bean
    public RedisTemplate<String, String> refreshTokenRedisTemplate(RedisConnectionFactory factory) {
        return stringRedisTemplate(factory);
    }

    /**
     * 이메일 인증 코드·시도 횟수·쿨다운·일일 한도 전용 템플릿.
     *
     * <p>직렬화 설정은 RT 템플릿과 같지만 빈을 분리한다 — 같은 타입의 빈이 둘이므로 주입 측은 <b>필드명</b>({@code
     * emailVerificationRedisTemplate})으로 대상을 특정한다.
     */
    @Bean
    public RedisTemplate<String, String> emailVerificationRedisTemplate(RedisConnectionFactory factory) {
        return stringRedisTemplate(factory);
    }

    /** 제출 전 가입 폼(JSON 문자열) 전용 템플릿. 위와 같은 이유로 빈을 분리한다. */
    @Bean
    public RedisTemplate<String, String> signupDraftRedisTemplate(RedisConnectionFactory factory) {
        return stringRedisTemplate(factory);
    }

    private RedisTemplate<String, String> stringRedisTemplate(RedisConnectionFactory factory) {
        RedisTemplate<String, String> redisTemplate = new RedisTemplate<>();
        redisTemplate.setConnectionFactory(factory);
        redisTemplate.setKeySerializer(new StringRedisSerializer());
        redisTemplate.setValueSerializer(new StringRedisSerializer());
        return redisTemplate;
    }
}
