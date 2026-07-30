package com.hiarc.hiarc.global.redis;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;

import com.hiarc.hiarc.global.properties.EmailVerificationProperties;
import java.time.Duration;
import java.util.List;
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
 * {@link EmailVerificationRedisService} 단위 테스트.
 *
 * <p>임베디드 Redis 를 들이지 않고 {@link RedisTemplate} 을 목킹한다 — 검증 대상은 키 스키마·TTL·카운터 규칙이지 Redis 자체가 아니다.
 */
@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
class EmailVerificationRedisServiceTest {

    private static final Long MEMBER_ID = 42L;

    @Mock
    private RedisTemplate<String, String> emailVerificationRedisTemplate;

    @Mock
    private ValueOperations<String, String> valueOperations;

    private final EmailVerificationProperties properties = new EmailVerificationProperties(
            300L, 60L, 5, 10, "no-reply@hiarc.test", List.of("mail.hongik.ac.kr", "g.hongik.ac.kr"));

    private EmailVerificationRedisService service;

    @BeforeEach
    void setUp() {
        service = new EmailVerificationRedisService(emailVerificationRedisTemplate, properties);
        given(emailVerificationRedisTemplate.opsForValue()).willReturn(valueOperations);
    }

    @Test
    @DisplayName("코드는 6자리 숫자로 생성된다")
    void generatesSixDigitCode() {
        for (int i = 0; i < 200; i++) {
            assertThat(service.generateCode()).matches("\\d{6}");
        }
    }

    @Test
    @DisplayName("코드는 {이메일}:{코드} 형식으로 TTL 5분과 함께 저장된다")
    void savesCodeWithTtl() {
        service.saveCode(MEMBER_ID, "hong@mail.hongik.ac.kr", "123456");

        verify(valueOperations)
                .set(eq("email:verify:code:42"), eq("hong@mail.hongik.ac.kr:123456"), eq(Duration.ofSeconds(300)));
    }

    @Test
    @DisplayName("코드를 새로 저장하면 이전 시도 횟수를 초기화한다")
    void saveCodeResetsAttempts() {
        service.saveCode(MEMBER_ID, "hong@mail.hongik.ac.kr", "123456");

        verify(emailVerificationRedisTemplate).delete("email:verify:attempt:42");
    }

    @Test
    @DisplayName("저장된 코드 엔트리를 읽는다")
    void readsCodeEntry() {
        given(valueOperations.get("email:verify:code:42")).willReturn("hong@mail.hongik.ac.kr:123456");

        assertThat(service.getCodeEntry(MEMBER_ID)).contains("hong@mail.hongik.ac.kr:123456");
    }

    @Test
    @DisplayName("코드가 없으면 빈 Optional")
    void missingCodeEntry() {
        given(valueOperations.get("email:verify:code:42")).willReturn(null);

        assertThat(service.getCodeEntry(MEMBER_ID)).isEmpty();
    }

    @Test
    @DisplayName("시도 횟수는 증가 후 값을 돌려주고 TTL 이 갱신된다")
    void increasesAttempt() {
        given(valueOperations.increment("email:verify:attempt:42")).willReturn(3L);

        assertThat(service.increaseAttempt(MEMBER_ID)).isEqualTo(3L);
        verify(emailVerificationRedisTemplate).expire("email:verify:attempt:42", Duration.ofSeconds(300));
    }

    @Test
    @DisplayName("쿨다운 키가 있으면 재발송을 막는다")
    void detectsCooldown() {
        given(emailVerificationRedisTemplate.hasKey("email:verify:cooldown:42")).willReturn(true);
        assertThat(service.isCoolingDown(MEMBER_ID)).isTrue();

        given(emailVerificationRedisTemplate.hasKey("email:verify:cooldown:42")).willReturn(false);
        assertThat(service.isCoolingDown(MEMBER_ID)).isFalse();
    }

    @Test
    @DisplayName("쿨다운은 60초 TTL 로 설정된다")
    void startsCooldown() {
        service.startCooldown(MEMBER_ID);

        verify(valueOperations).set("email:verify:cooldown:42", "1", Duration.ofSeconds(60));
    }

    @Test
    @DisplayName("일일 카운터는 첫 발송에서만 24시간 TTL 을 건다 (상한이 미끄러지지 않도록)")
    void setsDailyTtlOnlyOnFirstIncrement() {
        given(valueOperations.increment("email:verify:daily:42")).willReturn(1L);
        assertThat(service.increaseDailyCount(MEMBER_ID)).isEqualTo(1L);
        verify(emailVerificationRedisTemplate).expire("email:verify:daily:42", Duration.ofDays(1));

        given(valueOperations.increment("email:verify:daily:42")).willReturn(2L);
        assertThat(service.increaseDailyCount(MEMBER_ID)).isEqualTo(2L);
        verify(emailVerificationRedisTemplate, never()).expire(eq("email:verify:daily:42"), eq(Duration.ofDays(2)));
        verify(emailVerificationRedisTemplate).expire(eq("email:verify:daily:42"), any(Duration.class));
    }

    @Test
    @DisplayName("일일 발송 횟수를 읽는다 — 키가 없으면 0")
    void readsDailyCount() {
        given(valueOperations.get("email:verify:daily:42")).willReturn("7");
        assertThat(service.getDailyCount(MEMBER_ID)).isEqualTo(7L);

        given(valueOperations.get("email:verify:daily:42")).willReturn(null);
        assertThat(service.getDailyCount(MEMBER_ID)).isZero();
    }

    @Test
    @DisplayName("인증 성공 후 코드·시도 키만 지운다 (쿨다운·일일 한도는 유지)")
    void clearsOnlyCodeAndAttempt() {
        service.clearCode(MEMBER_ID);

        verify(emailVerificationRedisTemplate).delete("email:verify:code:42");
        verify(emailVerificationRedisTemplate).delete("email:verify:attempt:42");
        verify(emailVerificationRedisTemplate, never()).delete("email:verify:cooldown:42");
        verify(emailVerificationRedisTemplate, never()).delete("email:verify:daily:42");
    }
}
