package com.hiarc.hiarc.domain.rating.domain.vo;

import static org.assertj.core.api.Assertions.assertThat;

import com.hiarc.hiarc.domain.rating.domain.Rating;
import java.time.LocalDate;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;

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

    @Nested
    @DisplayName("isSolvedOn()")
    class IsSolvedOn {

        @Test
        @DisplayName("기준일이 그 날짜이고 첫 글자가 1이면 그 날 푼 것이다")
        void solvedOnDataDate() {
            Streak streak = Streak.createEmptyStreak();
            streak.completeDailyStreak();

            assertThat(streak.isSolvedOn(Rating.currentServiceDate())).isTrue();
        }

        @Test
        @DisplayName("초기화가 멈춰 기준일이 지난 날에 머물면 오늘 푼 것으로 보지 않는다")
        void staleDataIsNotToday() {
            Streak streak = Streak.createEmptyStreak();
            streak.completeDailyStreak();
            LocalDate frozenAt = Rating.currentServiceDate().minusDays(3);
            ReflectionTestUtils.setField(streak, "dataBasedAt", frozenAt);

            assertThat(streak.isSolvedOn(Rating.currentServiceDate())).isFalse();
            assertThat(streak.isSolvedOn(frozenAt)).isTrue();
        }
    }
}
