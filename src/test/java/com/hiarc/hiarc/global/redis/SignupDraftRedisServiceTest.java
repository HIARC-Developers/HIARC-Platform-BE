package com.hiarc.hiarc.global.redis;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.verify;

import com.hiarc.hiarc.global.properties.SignupDraftProperties;
import java.time.Duration;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.data.redis.core.ValueOperations;

/**
 * {@link SignupDraftRedisService} 단위 테스트.
 *
 * <p>{@link EmailVerificationRedisServiceTest} 와 같은 이유로 RedisTemplate 을 목킹한다 — 검증 대상은 키 스키마와 TTL 이다.
 */
@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
class SignupDraftRedisServiceTest {

    private static final Long MEMBER_ID = 42L;
    private static final String KEY = "signup:draft:42";

    @Mock
    private RedisTemplate<String, String> signupDraftRedisTemplate;

    @Mock
    private ValueOperations<String, String> valueOperations;

    private final SignupDraftProperties properties = new SignupDraftProperties(30L);

    private SignupDraftRedisService service;

    @BeforeEach
    void setUp() {
        service = new SignupDraftRedisService(signupDraftRedisTemplate, properties);
        given(signupDraftRedisTemplate.opsForValue()).willReturn(valueOperations);
    }

    @Test
    @DisplayName("draft 는 memberId 키에 설정된 TTL 로 저장된다")
    void savesWithConfiguredTtl() {
        service.save(MEMBER_ID, "{\"name\":\"홍길동\"}");

        verify(valueOperations).set(KEY, "{\"name\":\"홍길동\"}", Duration.ofDays(30));
    }

    @Test
    @DisplayName("저장된 draft 를 그대로 돌려준다")
    void findsStoredDraft() {
        given(valueOperations.get(KEY)).willReturn("{\"name\":\"홍길동\"}");

        assertThat(service.find(MEMBER_ID)).contains("{\"name\":\"홍길동\"}");
    }

    @Test
    @DisplayName("draft 가 없으면 빈 값이다")
    void findsNothingWhenAbsent() {
        given(valueOperations.get(KEY)).willReturn(null);

        assertThat(service.find(MEMBER_ID)).isEmpty();
    }

    @Test
    @DisplayName("존재 여부는 키 조회로 판정한다")
    void checksExistence() {
        given(signupDraftRedisTemplate.hasKey(KEY)).willReturn(true);
        assertThat(service.exists(MEMBER_ID)).isTrue();

        given(signupDraftRedisTemplate.hasKey(KEY)).willReturn(false);
        assertThat(service.exists(MEMBER_ID)).isFalse();

        // Redis 가 null 을 돌려줘도 false 로 떨어져야 한다.
        given(signupDraftRedisTemplate.hasKey(KEY)).willReturn(null);
        assertThat(service.exists(MEMBER_ID)).isFalse();
    }

    @Test
    @DisplayName("clear 는 draft 키를 지운다")
    void clearsDraft() {
        service.clear(MEMBER_ID);

        verify(signupDraftRedisTemplate).delete(KEY);
    }
}
