package com.hiarc.hiarc.global.redis;

import com.hiarc.hiarc.global.properties.SignupDraftProperties;
import java.time.Duration;
import java.util.Optional;
import lombok.RequiredArgsConstructor;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.stereotype.Service;

/**
 * 제출 전 가입 폼 저장소.
 *
 * <p>DB 가 아니라 Redis 인 이유는 스키마 마이그레이션을 피하려는 것만이 아니다 — 아직 검증되지 않은 학번을 {@code member} 테이블에 올려 두면 {@code
 * AuthService#signup} 의 학번 중복 검사가 <b>남의 가입</b>을 막는다. draft 는 제출 전까지 도메인 밖에 둔다.
 *
 * <pre>
 * signup:draft:{memberId}   가입 폼 JSON   TTL signup-draft.ttl-days
 * </pre>
 */
@Service
@RequiredArgsConstructor
public class SignupDraftRedisService {

    private static final String DRAFT_KEY_PREFIX = "signup:draft:";

    /** 필드명이 곧 빈 이름이다 — 같은 타입 템플릿이 여럿이므로 이름으로 구분된다. */
    private final RedisTemplate<String, String> signupDraftRedisTemplate;

    private final SignupDraftProperties properties;

    /** 저장할 때마다 TTL 을 새로 건다 — 작성 중인 사용자의 draft 가 도중에 만료되면 안 된다. */
    public void save(Long memberId, String payload) {
        signupDraftRedisTemplate.opsForValue().set(draftKey(memberId), payload, ttl());
    }

    public Optional<String> find(Long memberId) {
        return Optional.ofNullable(signupDraftRedisTemplate.opsForValue().get(draftKey(memberId)));
    }

    public boolean exists(Long memberId) {
        return Boolean.TRUE.equals(signupDraftRedisTemplate.hasKey(draftKey(memberId)));
    }

    public void clear(Long memberId) {
        signupDraftRedisTemplate.delete(draftKey(memberId));
    }

    private Duration ttl() {
        return Duration.ofDays(properties.ttlDays());
    }

    private String draftKey(Long memberId) {
        return DRAFT_KEY_PREFIX + memberId;
    }
}
