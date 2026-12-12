package com.hiarc.hiarc.global.solvedac.support;

import static com.hiarc.hiarc.global.solvedac.SolvedAcCallPurpose.BATCH;
import static com.hiarc.hiarc.global.solvedac.SolvedAcCallPurpose.INTERACTIVE;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.hiarc.hiarc.global.properties.SolvedAcProperties;
import com.hiarc.hiarc.global.solvedac.exception.SolvedAcRateLimitedException;
import java.time.Duration;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

/**
 * {@link SolvedAcRateLimiter} 단위 테스트.
 *
 * <p>가짜 단조 시계({@link SolvedAcTestClock})로 돌려 충전·대기를 결정적으로 검증한다. 실제로 자는 테스트는 없다.
 */
class SolvedAcRateLimiterTest {

    /** 계산이 쉬운 작은 버킷: 10유닛, 초당 2, reserve 3, 배치 초당 1.6(625ms 간격). */
    private static final SolvedAcProperties.RateLimit SMALL = new SolvedAcProperties.RateLimit(10, 2, 3, 1.6);

    private final SolvedAcTestClock clock = new SolvedAcTestClock();

    @AfterEach
    void clearInterruptFlag() {
        // 인터럽트 테스트가 남긴 플래그가 다른 테스트로 새지 않게 한다.
        Thread.interrupted();
    }

    private static void drainTo(SolvedAcRateLimiter limiter, long remaining) {
        while (limiter.availableTokens() > remaining) {
            assertThat(limiter.tryAcquire(INTERACTIVE)).isTrue();
        }
    }

    @Nested
    @DisplayName("버킷 충전")
    class Refill {

        @Test
        @DisplayName("가득 찬 상태로 시작한다")
        void startsFull() {
            SolvedAcRateLimiter limiter = clock.newLimiter(SolvedAcTestClock.DEFAULT_RATE_LIMIT);

            assertThat(limiter.availableTokens()).isEqualTo(600);
        }

        @Test
        @DisplayName("초당 refill-per-second 씩 연속으로 채워지고 capacity 에서 멈춘다")
        void refillsContinuouslyUpToCapacity() {
            SolvedAcRateLimiter limiter = clock.newLimiter(SMALL);
            drainTo(limiter, 0);
            assertThat(limiter.tryAcquire(INTERACTIVE)).isFalse();

            clock.advance(Duration.ofMillis(1500));
            assertThat(limiter.availableTokens()).isEqualTo(3);

            clock.advance(Duration.ofHours(1));
            assertThat(limiter.availableTokens()).isEqualTo(10);
        }

        @Test
        @DisplayName("canAcquire 는 예산을 쓰지 않는다")
        void canAcquireDoesNotConsume() {
            SolvedAcRateLimiter limiter = clock.newLimiter(SMALL);

            assertThat(limiter.canAcquire(INTERACTIVE)).isTrue();
            assertThat(limiter.canAcquire(BATCH)).isTrue();
            assertThat(limiter.availableTokens()).isEqualTo(10);
        }
    }

    @Nested
    @DisplayName("배치 규칙")
    class Batch {

        @Test
        @DisplayName("배치는 쓰고 난 뒤에도 reserve 가 남을 때만 통과하고, 사람이 기다리는 호출은 reserve 까지 쓴다")
        void batchLeavesReserve() {
            SolvedAcRateLimiter limiter = clock.newLimiter(SMALL);
            drainTo(limiter, 4);

            assertThat(limiter.tryAcquire(BATCH)).isTrue(); // 4 → 3 (= reserve)
            clock.advance(Duration.ofMillis(625)); // 다음 슬롯. 그사이 1.25유닛 충전 → 4.25
            assertThat(limiter.tryAcquire(BATCH)).isTrue(); // 4.25 → 3.25
            clock.advance(Duration.ofMillis(625)); // 3.25 + 1.25 = 4.5
            assertThat(limiter.tryAcquire(BATCH)).isTrue(); // 4.5 → 3.5

            drainTo(limiter, 0);
            assertThat(limiter.availableTokens()).isZero();
            assertThat(limiter.canAcquire(BATCH)).isFalse();
        }

        @Test
        @DisplayName("reserve 바로 위에서는 배치가 멈추고 INTERACTIVE 는 계속 통과한다")
        void reserveIsForInteractive() {
            SolvedAcRateLimiter limiter = clock.newLimiter(SMALL);
            drainTo(limiter, 3);

            assertThat(limiter.tryAcquire(BATCH)).isFalse();
            assertThat(limiter.tryAcquire(INTERACTIVE)).isTrue();
        }

        @Test
        @DisplayName("배치 호출은 batch-per-second 간격의 슬롯마다 하나씩만 나간다")
        void batchSlotsSpaceCalls() {
            SolvedAcRateLimiter limiter = clock.newLimiter(SolvedAcTestClock.DEFAULT_RATE_LIMIT);

            assertThat(limiter.tryAcquire(BATCH)).isTrue();
            assertThat(limiter.tryAcquire(BATCH)).isFalse();

            clock.advance(Duration.ofMillis(624));
            assertThat(limiter.tryAcquire(BATCH)).isFalse();

            clock.advance(Duration.ofMillis(1));
            assertThat(limiter.tryAcquire(BATCH)).isTrue();
        }

        @Test
        @DisplayName("INTERACTIVE 호출은 배치 슬롯을 소모하지 않는다")
        void interactiveDoesNotTakeBatchSlot() {
            SolvedAcRateLimiter limiter = clock.newLimiter(SolvedAcTestClock.DEFAULT_RATE_LIMIT);

            assertThat(limiter.tryAcquire(INTERACTIVE)).isTrue();
            assertThat(limiter.tryAcquire(BATCH)).isTrue();
        }

        @Test
        @DisplayName("acquire(BATCH) 는 다음 슬롯까지는 기다린다")
        void acquireBatchWaitsForNextSlot() {
            SolvedAcRateLimiter limiter = clock.newLimiter(SolvedAcTestClock.DEFAULT_RATE_LIMIT);

            limiter.acquire(BATCH);
            limiter.acquire(BATCH);

            assertThat(clock.sleeps()).containsExactly(Duration.ofMillis(625));
            // 기다리는 동안 1.25유닛이 채워져 다시 가득 찼다가(600) 두 번째 호출이 1유닛을 쓴다.
            assertThat(limiter.availableTokens()).isEqualTo(599);
        }

        @Test
        @DisplayName("acquire(BATCH) 는 슬롯 한 칸보다 오래 기다려야 하면 기다리지 않고 실패한다")
        void acquireBatchFailsFastWhenBudgetIsLow() {
            SolvedAcRateLimiter limiter = clock.newLimiter(SMALL);
            drainTo(limiter, 0);

            // reserve(3) 위로 1유닛이 생기려면 4유닛, 2초가 필요하다.
            assertThatThrownBy(() -> limiter.acquire(BATCH))
                    .isInstanceOfSatisfying(SolvedAcRateLimitedException.class, e -> assertThat(e.getRetryAfter())
                            .isEqualTo(Duration.ofSeconds(2)));
            assertThat(clock.sleeps()).isEmpty();
        }
    }

    @Nested
    @DisplayName("사람이 기다리는 호출")
    class Interactive {

        @Test
        @DisplayName("예산이 없으면 최대 2초까지 기다렸다가 통과한다")
        void waitsUpToTwoSeconds() {
            SolvedAcRateLimiter limiter = clock.newLimiter(SMALL);
            drainTo(limiter, 0);

            limiter.acquire(INTERACTIVE);

            assertThat(clock.sleeps()).containsExactly(Duration.ofMillis(500));
            assertThat(limiter.availableTokens()).isZero();
        }

        @Test
        @DisplayName("2초 안에 예산이 생기지 않으면 기다리지 않고 바로 실패한다")
        void failsWhenWaitExceedsTwoSeconds() {
            SolvedAcRateLimiter limiter = clock.newLimiter(SMALL);
            limiter.pause(Duration.ofSeconds(30));

            assertThatThrownBy(() -> limiter.acquire(INTERACTIVE))
                    .isInstanceOfSatisfying(SolvedAcRateLimitedException.class, e -> assertThat(e.getRetryAfter())
                            .isEqualTo(Duration.ofSeconds(30)));
            assertThat(clock.sleeps()).isEmpty();
        }

        @Test
        @DisplayName("기다리는 중에 인터럽트되면 플래그를 되살리고 실패한다")
        void interruptedWhileWaiting() {
            SolvedAcRateLimiter limiter = new SolvedAcRateLimiter(SMALL, clock, nanos -> {
                throw new InterruptedException();
            });
            drainTo(limiter, 0);

            assertThatThrownBy(() -> limiter.acquire(INTERACTIVE)).isInstanceOf(SolvedAcRateLimitedException.class);
            assertThat(Thread.currentThread().isInterrupted()).isTrue();
        }
    }

    @Nested
    @DisplayName("서버 상태 반영")
    class ServerFeedback {

        @Test
        @DisplayName("X-RateLimit-Remaining 은 로컬 잔량보다 작을 때만 반영한다")
        void correctsRemainingDownwardOnly() {
            SolvedAcRateLimiter limiter = clock.newLimiter(SolvedAcTestClock.DEFAULT_RATE_LIMIT);

            limiter.correctRemaining(100);
            assertThat(limiter.availableTokens()).isEqualTo(100);

            limiter.correctRemaining(500);
            assertThat(limiter.availableTokens()).isEqualTo(100);

            limiter.correctRemaining(-5);
            assertThat(limiter.availableTokens()).isZero();
        }

        @Test
        @DisplayName("429 를 받으면 Retry-After 동안 모든 목적을 막고, 그 뒤로는 0 부터 다시 채운다")
        void pausesEveryPurposeAndResumes() {
            SolvedAcRateLimiter limiter = clock.newLimiter(SolvedAcTestClock.DEFAULT_RATE_LIMIT);

            limiter.pause(Duration.ofSeconds(5));
            assertThat(limiter.canAcquire(INTERACTIVE)).isFalse();
            assertThat(limiter.canAcquire(BATCH)).isFalse();

            clock.advance(Duration.ofSeconds(5));
            assertThat(limiter.availableTokens()).isEqualTo(10);
            assertThat(limiter.canAcquire(INTERACTIVE)).isTrue();
            // 배치는 reserve(120) 위로 1유닛이 생길 때까지 더 기다린다: (121 - 10) / 2 = 55.5초
            assertThat(limiter.canAcquire(BATCH)).isFalse();

            clock.advance(Duration.ofMillis(55_499));
            assertThat(limiter.canAcquire(BATCH)).isFalse();
            clock.advance(Duration.ofMillis(2));
            assertThat(limiter.canAcquire(BATCH)).isTrue();
        }

        @Test
        @DisplayName("더 짧은 정지가 와도 이미 걸린 긴 정지를 줄이지 않는다")
        void longerPauseWins() {
            SolvedAcRateLimiter limiter = clock.newLimiter(SolvedAcTestClock.DEFAULT_RATE_LIMIT);

            limiter.pause(Duration.ofSeconds(10));
            limiter.pause(Duration.ofSeconds(2));

            clock.advance(Duration.ofSeconds(2));
            assertThat(limiter.canAcquire(INTERACTIVE)).isFalse();

            clock.advance(Duration.ofSeconds(8));
            assertThat(limiter.canAcquire(INTERACTIVE)).isTrue();
        }

        @Test
        @DisplayName("나노초로 바꿀 수 없을 만큼 긴 정지도 예외 없이 상한(1시간)으로 자른다")
        void capsPauseLength() {
            SolvedAcRateLimiter limiter = clock.newLimiter(SolvedAcTestClock.DEFAULT_RATE_LIMIT);

            limiter.pause(Duration.ofDays(365L * 1000));

            clock.advance(SolvedAcRetryAfter.MAX.minusMillis(1));
            assertThat(limiter.canAcquire(INTERACTIVE)).isFalse();
            clock.advance(Duration.ofMillis(1));
            assertThat(limiter.canAcquire(INTERACTIVE)).isTrue();
        }
    }
}
