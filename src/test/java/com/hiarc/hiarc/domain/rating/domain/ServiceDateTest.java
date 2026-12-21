package com.hiarc.hiarc.domain.rating.domain;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.LocalDate;
import java.time.LocalDateTime;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

/**
 * {@link ServiceDate} 단위 테스트.
 *
 * <p>{@link ServiceDate#current()} 는 {@code now()} 의존이므로 직접 단언하지 않고, 파라미터 버전 {@link
 * ServiceDate#of(LocalDateTime)} 만 테스트한다(계획 함정 #3).
 */
class ServiceDateTest {

    @Nested
    @DisplayName("of() 06시 경계")
    class Of {

        @Test
        @DisplayName("06:00은 당일로 간주한다")
        void at6am_sameDay() {
            LocalDateTime at6 = LocalDateTime.of(2025, 3, 10, 6, 0);

            assertThat(ServiceDate.of(at6)).isEqualTo(LocalDate.of(2025, 3, 10));
        }

        @Test
        @DisplayName("05:59는 전일로 간주한다")
        void at559am_previousDay() {
            LocalDateTime at559 = LocalDateTime.of(2025, 3, 10, 5, 59);

            assertThat(ServiceDate.of(at559)).isEqualTo(LocalDate.of(2025, 3, 9));
        }

        @Test
        @DisplayName("자정(00:00)은 전일로 간주한다")
        void atMidnight_previousDay() {
            LocalDateTime midnight = LocalDateTime.of(2025, 3, 10, 0, 0);

            assertThat(ServiceDate.of(midnight)).isEqualTo(LocalDate.of(2025, 3, 9));
        }

        @Test
        @DisplayName("23:59는 당일로 간주한다")
        void lateNight_sameDay() {
            LocalDateTime late = LocalDateTime.of(2025, 3, 10, 23, 59);

            assertThat(ServiceDate.of(late)).isEqualTo(LocalDate.of(2025, 3, 10));
        }
    }
}
