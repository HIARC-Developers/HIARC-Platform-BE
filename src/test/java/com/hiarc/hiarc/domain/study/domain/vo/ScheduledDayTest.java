package com.hiarc.hiarc.domain.study.domain.vo;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.DayOfWeek;
import java.util.Arrays;
import java.util.List;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

/**
 * {@link ScheduledDay} 도메인 VO 단위 테스트.
 *
 * <p>요일 집합을 {@code 1 << DayOfWeek.getValue()} 비트로 인코딩한다(MONDAY=1 … SUNDAY=7).
 */
class ScheduledDayTest {

    @Nested
    @DisplayName("from() / isScheduledAt()")
    class FromAndIsScheduledAt {

        @Test
        @DisplayName("단일 요일 인코딩 시 해당 요일만 스케줄됨")
        void singleDay() {
            ScheduledDay scheduledDay = ScheduledDay.from(List.of(DayOfWeek.MONDAY));

            assertThat(scheduledDay.isScheduledAt(DayOfWeek.MONDAY)).isTrue();
            assertThat(scheduledDay.isScheduledAt(DayOfWeek.TUESDAY)).isFalse();
            assertThat(scheduledDay.isScheduledAt(DayOfWeek.SUNDAY)).isFalse();
        }

        @Test
        @DisplayName("일요일(값 7) 경계도 정상 인코딩된다")
        void sundayBoundary() {
            ScheduledDay scheduledDay = ScheduledDay.from(List.of(DayOfWeek.SUNDAY));

            assertThat(scheduledDay.isScheduledAt(DayOfWeek.SUNDAY)).isTrue();
            assertThat(scheduledDay.getDaysOfWeek()).containsExactly(DayOfWeek.SUNDAY);
        }

        @Test
        @DisplayName("중복 요일은 집합으로 처리되어 한 번만 반영된다")
        void duplicatesAreDeduplicated() {
            ScheduledDay scheduledDay =
                    ScheduledDay.from(Arrays.asList(DayOfWeek.MONDAY, DayOfWeek.MONDAY, DayOfWeek.MONDAY));

            assertThat(scheduledDay.getDaysOfWeek()).containsExactly(DayOfWeek.MONDAY);
        }
    }

    @Nested
    @DisplayName("getDaysOfWeek()")
    class GetDaysOfWeek {

        @Test
        @DisplayName("여러 요일은 월→일 순서(요일 값 오름차순)로 반환된다")
        void multipleDaysReturnedInOrder() {
            ScheduledDay scheduledDay =
                    ScheduledDay.from(Arrays.asList(DayOfWeek.FRIDAY, DayOfWeek.MONDAY, DayOfWeek.WEDNESDAY));

            assertThat(scheduledDay.getDaysOfWeek())
                    .containsExactly(DayOfWeek.MONDAY, DayOfWeek.WEDNESDAY, DayOfWeek.FRIDAY);
        }

        @Test
        @DisplayName("모든 요일 인코딩 시 7개 전부 반환된다")
        void allDays() {
            ScheduledDay scheduledDay = ScheduledDay.from(Arrays.asList(DayOfWeek.values()));

            assertThat(scheduledDay.getDaysOfWeek()).containsExactly(DayOfWeek.values());
        }

        @Test
        @DisplayName("빈 입력이면 스케줄이 없다")
        void emptyInput() {
            ScheduledDay scheduledDay = ScheduledDay.from(List.of());

            assertThat(scheduledDay.getDaysOfWeek()).isEmpty();
            for (DayOfWeek day : DayOfWeek.values()) {
                assertThat(scheduledDay.isScheduledAt(day)).isFalse();
            }
        }

        @Test
        @DisplayName("기본 생성자는 스케줄이 없다(raw=0)")
        void defaultConstructorEmpty() {
            assertThat(new ScheduledDay().getDaysOfWeek()).isEmpty();
        }
    }
}
