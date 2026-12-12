package com.hiarc.hiarc.global.solvedac.support;

import com.hiarc.hiarc.global.properties.SolvedAcProperties;
import com.hiarc.hiarc.global.solvedac.SolvedAcCallPurpose;
import com.hiarc.hiarc.global.solvedac.exception.SolvedAcRateLimitedException;
import java.time.Duration;
import java.util.Objects;
import java.util.concurrent.TimeUnit;
import java.util.function.LongSupplier;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;

/**
 * solved.ac 앱 공용 예산(사용자 토큰 없는 요청)을 흉내 내는 로컬 토큰 버킷.
 *
 * <p>solved.ac 는 앱 공용 예산과 호출자(주소)별 예산을 따로 두지만, 우리 서버의 요청은 모두 같은 주소에서 나가므로 두 예산이 같은 속도로 줄어든다.
 * 그래서 버킷 하나로 둘 다 지킨다. 버킷은 가득 찬 상태로 시작하고 초당 {@code refillPerSecond} 씩 연속으로 채워진다.
 *
 * <p>목적별 규칙은 {@link SolvedAcCallPurpose} 에 있다. 이 밖에 두 가지로 서버 상태를 따라간다.
 *
 * <ul>
 *   <li>응답의 {@code X-RateLimit-Remaining} 이 로컬 잔량보다 작으면 그 값으로 내린다({@link #correctRemaining}). 올리지는 않는다
 *   <li>{@code 429} 를 받으면 {@code Retry-After} 동안 모든 목적의 호출을 막고 잔량을 0 으로 둔다({@link #pause}). 서버 버킷이 비어
 *       있다는 뜻이므로, 그 뒤로는 로컬 버킷도 0 부터 다시 채워진다
 * </ul>
 *
 * <p>사용자 토큰({@code Authorization})이 붙은 요청은 이 버킷과 관계가 없다. solved.ac 가 그 요청을 사용자별 예산과 사용자 토큰용 공용
 * 예산에서 차감하기 때문이다. 이 구분은 {@link SolvedAcRateLimitInterceptor} 와 파사드가 지킨다.
 *
 * <p>서버가 한 대이고 경합하는 호출자는 레이팅 워커 하나와 요청 스레드 몇 개뿐이라 {@code synchronized} 로 충분하다. 기다리는 동안에는 잠금을 쥐고
 * 있지 않는다.
 */
@Component
public class SolvedAcRateLimiter {

    /** 사람이 기다리는 호출을 붙잡아 둘 수 있는 최대 시간. */
    static final Duration INTERACTIVE_MAX_WAIT = Duration.ofSeconds(2);

    private static final double NANOS_PER_SECOND = 1_000_000_000d;

    private final double capacity;
    private final double reserve;
    private final double refillPerSecond;
    private final long batchIntervalNanos;
    private final LongSupplier nanoClock;
    private final Sleeper sleeper;

    private double tokens;
    private long lastRefillNanos;
    private long nextBatchSlotNanos;
    private long pausedUntilNanos;

    @Autowired
    public SolvedAcRateLimiter(SolvedAcProperties properties) {
        this(properties.rateLimit(), System::nanoTime, nanos -> TimeUnit.NANOSECONDS.sleep(nanos));
    }

    /** 시간과 대기를 바꿔 끼울 수 있는 생성자. 테스트가 가짜 시계로 충전·대기를 결정적으로 검증한다. */
    SolvedAcRateLimiter(SolvedAcProperties.RateLimit config, LongSupplier nanoClock, Sleeper sleeper) {
        Objects.requireNonNull(config, "config");
        this.capacity = config.capacity();
        this.reserve = config.reserve();
        this.refillPerSecond = config.refillPerSecond();
        this.batchIntervalNanos = Math.round(NANOS_PER_SECOND / config.batchPerSecond());
        this.nanoClock = nanoClock;
        this.sleeper = sleeper;

        long now = nanoClock.getAsLong();
        this.tokens = capacity;
        this.lastRefillNanos = now;
        this.nextBatchSlotNanos = now;
        this.pausedUntilNanos = now;
    }

    /**
     * 예산을 1유닛 받는다. 모자라면 목적별 최대 대기 시간({@code INTERACTIVE} 2초, {@code BATCH} 배치 슬롯 한 칸) 안에서 기다린다.
     *
     * @throws SolvedAcRateLimitedException 최대 대기 시간 안에 받을 수 없을 때. 다시 시도해도 되는 시점을 싣는다
     */
    public void acquire(SolvedAcCallPurpose purpose) {
        Objects.requireNonNull(purpose, "purpose");
        long deadline = nanoClock.getAsLong() + maxWaitNanos(purpose);
        while (true) {
            long waitNanos;
            synchronized (this) {
                long now = nanoClock.getAsLong();
                refill(now);
                waitNanos = waitNanos(purpose, now);
                if (waitNanos == 0) {
                    consume(purpose, now);
                    return;
                }
                if (now + waitNanos - deadline > 0) {
                    throw new SolvedAcRateLimitedException(Duration.ofNanos(waitNanos));
                }
            }
            sleep(waitNanos);
        }
    }

    /** 기다리지 않고 지금 받을 수 있으면 1유닛을 받고 {@code true}. */
    public synchronized boolean tryAcquire(SolvedAcCallPurpose purpose) {
        Objects.requireNonNull(purpose, "purpose");
        long now = nanoClock.getAsLong();
        refill(now);
        if (waitNanos(purpose, now) > 0) {
            return false;
        }
        consume(purpose, now);
        return true;
    }

    /** 지금 받을 수 있는지만 본다. 예산을 쓰지 않는다 — 레이팅 워커가 큐에서 회원을 꺼낼지 정할 때 쓴다. */
    public synchronized boolean canAcquire(SolvedAcCallPurpose purpose) {
        Objects.requireNonNull(purpose, "purpose");
        long now = nanoClock.getAsLong();
        refill(now);
        return waitNanos(purpose, now) == 0;
    }

    /** 현재 로컬 잔량(내림). 지표 로그용. */
    public synchronized long availableTokens() {
        refill(nanoClock.getAsLong());
        return (long) Math.floor(tokens);
    }

    /** 서버가 알려 준 잔량이 로컬보다 작으면 그 값으로 내린다. 올리지는 않는다 — 진행 중인 요청이 서버에 아직 반영되지 않았을 수 있다. */
    public synchronized void correctRemaining(long remaining) {
        refill(nanoClock.getAsLong());
        if (remaining < tokens) {
            tokens = Math.max(0, remaining);
        }
    }

    /**
     * {@code 429} 를 받았다. {@code retryAfter} 동안 모든 목적의 호출을 막고 잔량을 0 으로 둔다. 이미 더 길게 멈춰 있으면 그대로 둔다. 응답을 받은 뒤
     * 인터셉터에서 불리므로 예외를 던지지 않도록 {@link SolvedAcRetryAfter#MAX} 로 자른다.
     */
    public synchronized void pause(Duration retryAfter) {
        Objects.requireNonNull(retryAfter, "retryAfter");
        Duration bounded = retryAfter.isNegative()
                ? Duration.ZERO
                : retryAfter.compareTo(SolvedAcRetryAfter.MAX) > 0 ? SolvedAcRetryAfter.MAX : retryAfter;
        long now = nanoClock.getAsLong();
        refill(now);
        long until = now + bounded.toNanos();
        if (until - pausedUntilNanos > 0) {
            pausedUntilNanos = until;
        }
        tokens = 0;
    }

    private void refill(long now) {
        long elapsed = now - lastRefillNanos;
        if (elapsed > 0) {
            tokens = Math.min(capacity, tokens + elapsed * refillPerSecond / NANOS_PER_SECOND);
            lastRefillNanos = now;
        }
    }

    /** 이 목적으로 1유닛을 받기까지 기다려야 하는 시간. 0 이면 지금 받을 수 있다. */
    private long waitNanos(SolvedAcCallPurpose purpose, long now) {
        long pauseWait = Math.max(0, pausedUntilNanos - now);
        // 배치는 쓰고 난 뒤에도 reserve 가 남아야 한다.
        double needed = purpose == SolvedAcCallPurpose.BATCH ? reserve + 1 : 1;
        long tokenWait =
                tokens >= needed ? 0 : (long) Math.ceil((needed - tokens) * NANOS_PER_SECOND / refillPerSecond);
        long slotWait = purpose == SolvedAcCallPurpose.BATCH ? Math.max(0, nextBatchSlotNanos - now) : 0;
        // 멈춘 동안에도 버킷은 채워지므로 세 대기는 더하지 않고 가장 긴 것을 따른다.
        return Math.max(pauseWait, Math.max(tokenWait, slotWait));
    }

    private void consume(SolvedAcCallPurpose purpose, long now) {
        tokens -= 1;
        if (purpose == SolvedAcCallPurpose.BATCH) {
            nextBatchSlotNanos = now + batchIntervalNanos;
        }
    }

    private long maxWaitNanos(SolvedAcCallPurpose purpose) {
        return switch (purpose) {
            case INTERACTIVE -> INTERACTIVE_MAX_WAIT.toNanos();
            case BATCH -> batchIntervalNanos;
        };
    }

    private void sleep(long nanos) {
        try {
            sleeper.sleep(nanos);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new SolvedAcRateLimitedException(Duration.ofNanos(nanos));
        }
    }

    /** 대기 방법. 운영은 {@link TimeUnit#sleep}, 테스트는 가짜 시계를 앞으로 돌린다. */
    @FunctionalInterface
    interface Sleeper {
        void sleep(long nanos) throws InterruptedException;
    }
}
