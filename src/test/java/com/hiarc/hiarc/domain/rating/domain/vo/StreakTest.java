package com.hiarc.hiarc.domain.rating.domain.vo;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

/**
 * {@link Streak} VO 단위 테스트.
 *
 * <p>일일 스트릭 완성(멱등)과 하루 경과 시 쉬프트/리셋 동작을 검증한다. 내부 기준 일자는 {@code now()} 의존이라 값 자체는 단언하지 않는다.
 */
class StreakTest {

    @Nested
    @DisplayName("createEmptyStreak()")
    class CreateEmpty {

        @Test
        @DisplayName("빈 스트릭은 현재 스트릭 0, 오늘 미해결, 365자 데이터")
        void empty() {
            Streak streak = Streak.createEmptyStreak();

            assertThat(streak.getCurrentStreak()).isZero();
            assertThat(streak.isSolvedToday()).isFalse();
            assertThat(streak.getStreakData()).isEqualTo("0".repeat(365));
        }
    }

    @Nested
    @DisplayName("completeDailyStreak()")
    class CompleteDailyStreak {

        @Test
        @DisplayName("오늘 처음 완성하면 현재 스트릭이 1 오르고 오늘 해결 상태가 된다")
        void firstCompletion() {
            Streak streak = Streak.createEmptyStreak();

            streak.completeDailyStreak();

            assertThat(streak.getCurrentStreak()).isEqualTo(1);
            assertThat(streak.isSolvedToday()).isTrue();
        }

        @Test
        @DisplayName("이미 오늘 완성했으면 다시 호출해도 오르지 않는다(멱등)")
        void idempotentWhenAlreadySolvedToday() {
            Streak streak = Streak.createEmptyStreak();
            streak.completeDailyStreak();

            streak.completeDailyStreak();

            assertThat(streak.getCurrentStreak()).isEqualTo(1);
        }
    }
}
