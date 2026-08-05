package com.hiarc.hiarc.global.redis;

import com.hiarc.hiarc.global.properties.EmailVerificationProperties;
import java.security.SecureRandom;
import java.time.Duration;
import java.util.Optional;
import lombok.RequiredArgsConstructor;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.stereotype.Service;

/**
 * 이메일 인증 상태 저장소.
 *
 * <p>키가 전부 TTL 을 갖기 때문에 만료 코드를 지우는 스케줄러가 필요 없다({@link RefreshTokenRedisService} 와 같은 패턴). 무차별 대입 방어는 네
 * 갈래다 — 코드 TTL, 시도 횟수 상한, 재발송 쿨다운, 일일 발송 상한.
 *
 * <pre>
 * email:verify:code:{memberId}      {정규화이메일}:{코드}   TTL 5분
 * email:verify:attempt:{memberId}   시도 횟수              TTL 5분
 * email:verify:cooldown:{memberId}  1                     TTL 60초
 * email:verify:daily:{memberId}     발송 횟수              TTL 24시간
 * </pre>
 */
@Service
@RequiredArgsConstructor
public class EmailVerificationRedisService {

    private static final String CODE_KEY_PREFIX = "email:verify:code:";
    private static final String ATTEMPT_KEY_PREFIX = "email:verify:attempt:";
    private static final String COOLDOWN_KEY_PREFIX = "email:verify:cooldown:";
    private static final String DAILY_KEY_PREFIX = "email:verify:daily:";

    private static final Duration DAILY_TTL = Duration.ofDays(1);
    private static final int CODE_BOUND = 1_000_000; // 6자리
    private static final String CODE_FORMAT = "%06d";

    private static final SecureRandom RANDOM = new SecureRandom();

    /** 필드명이 곧 빈 이름이다 — refreshTokenRedisTemplate 과 타입이 같으므로 이름으로 구분된다. */
    private final RedisTemplate<String, String> emailVerificationRedisTemplate;

    private final EmailVerificationProperties properties;

    /** 추측을 어렵게 하려고 SecureRandom 을 쓴다 — 6자리라 TTL·시도 상한과 함께여야 의미가 있다. */
    public String generateCode() {
        return String.format(CODE_FORMAT, RANDOM.nextInt(CODE_BOUND));
    }

    /** 코드를 저장하면서 시도 횟수를 초기화한다 — 재발송이 곧 시도 카운터 리셋이다. */
    public void saveCode(Long memberId, String normalizedEmail, String code) {
        emailVerificationRedisTemplate.opsForValue().set(codeKey(memberId), normalizedEmail + ":" + code, codeTtl());
        emailVerificationRedisTemplate.delete(attemptKey(memberId));
    }

    /** 저장 형식은 {@code {정규화이메일}:{코드}} 다 — 다른 주소로 받은 코드를 재사용하지 못하게 이메일을 함께 묶는다. */
    public Optional<String> getCodeEntry(Long memberId) {
        return Optional.ofNullable(emailVerificationRedisTemplate.opsForValue().get(codeKey(memberId)));
    }

    /** 증가 후의 시도 횟수를 돌려준다. 키가 없으면 1부터 시작한다. */
    public long increaseAttempt(Long memberId) {
        Long attempts = emailVerificationRedisTemplate.opsForValue().increment(attemptKey(memberId));
        emailVerificationRedisTemplate.expire(attemptKey(memberId), codeTtl());
        return attempts == null ? 0L : attempts;
    }

    public boolean isCoolingDown(Long memberId) {
        return Boolean.TRUE.equals(emailVerificationRedisTemplate.hasKey(cooldownKey(memberId)));
    }

    public void startCooldown(Long memberId) {
        emailVerificationRedisTemplate
                .opsForValue()
                .set(cooldownKey(memberId), "1", Duration.ofSeconds(properties.cooldownSeconds()));
    }

    /** 증가 후의 일일 발송 횟수를 돌려준다. */
    public long increaseDailyCount(Long memberId) {
        Long count = emailVerificationRedisTemplate.opsForValue().increment(dailyKey(memberId));
        // 첫 발송에서만 TTL 을 건다 — 매번 갱신하면 하루 상한이 미끄러진다.
        if (count != null && count == 1L) {
            emailVerificationRedisTemplate.expire(dailyKey(memberId), DAILY_TTL);
        }
        return count == null ? 0L : count;
    }

    public long getDailyCount(Long memberId) {
        String count = emailVerificationRedisTemplate.opsForValue().get(dailyKey(memberId));
        return count == null ? 0L : Long.parseLong(count);
    }

    /** 인증 성공 후 코드·시도 키를 정리한다. 쿨다운·일일 한도는 발송 억제 목적이라 남겨 둔다. */
    public void clearCode(Long memberId) {
        emailVerificationRedisTemplate.delete(codeKey(memberId));
        emailVerificationRedisTemplate.delete(attemptKey(memberId));
    }

    private Duration codeTtl() {
        return Duration.ofSeconds(properties.codeTtlSeconds());
    }

    private String codeKey(Long memberId) {
        return CODE_KEY_PREFIX + memberId;
    }

    private String attemptKey(Long memberId) {
        return ATTEMPT_KEY_PREFIX + memberId;
    }

    private String cooldownKey(Long memberId) {
        return COOLDOWN_KEY_PREFIX + memberId;
    }

    private String dailyKey(Long memberId) {
        return DAILY_KEY_PREFIX + memberId;
    }
}
