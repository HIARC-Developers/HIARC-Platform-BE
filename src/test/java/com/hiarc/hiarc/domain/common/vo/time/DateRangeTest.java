package com.hiarc.hiarc.domain.common.vo.time;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.LocalDate;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

/**
 * {@link DateRange} 도메인 VO 단위 테스트.
 *
 * <p>시간 로직에 Clock 주입이 없어 내부에서 {@code LocalDate.now()} 를 직접 호출하므로, 모든 경계는 오늘 기준 상대 날짜로 구성한다.
 */
class DateRangeTest {

    private static final LocalDate TODAY = LocalDate.now();
    private static final LocalDate YESTERDAY = TODAY.minusDays(1);
    private static final LocalDate TOMORROW = TODAY.plusDays(1);

    @Nested
    @DisplayName("isBeforeRange()")
    class IsBeforeRange {

        @Test
        @DisplayName("시작일이 미래이면 아직 시작 전이다")
        void startInFuture_returnsTrue() {
            assertThat(new DateRange(TOMORROW, TOMORROW.plusDays(3)).isBeforeRange())
                    .isTrue();
        }

        @Test
        @DisplayName("시작일이 오늘이면 시작 전이 아니다(경계 포함)")
        void startToday_returnsFalse() {
            assertThat(new DateRange(TODAY, TOMORROW).isBeforeRange()).isFalse();
        }

        @Test
        @DisplayName("시작일이 과거이면 시작 전이 아니다")
        void startInPast_returnsFalse() {
            assertThat(new DateRange(YESTERDAY, TOMORROW).isBeforeRange()).isFalse();
        }

        @Test
        @DisplayName("시작일이 null이면 시작 전이 아니다")
        void startNull_returnsFalse() {
            assertThat(new DateRange(null, TOMORROW).isBeforeRange()).isFalse();
        }
    }

    @Nested
    @DisplayName("isRangeNow()")
    class IsRangeNow {

        @Test
        @DisplayName("오늘이 구간 내부이면 true")
        void nowInside_returnsTrue() {
            assertThat(new DateRange(YESTERDAY, TOMORROW).isRangeNow()).isTrue();
        }

        @Test
        @DisplayName("오늘이 시작일과 같으면 true(시작 경계 포함)")
        void nowAtStart_returnsTrue() {
            assertThat(new DateRange(TODAY, TOMORROW).isRangeNow()).isTrue();
        }

        @Test
        @DisplayName("오늘이 종료일과 같으면 true(종료 경계 포함)")
        void nowAtEnd_returnsTrue() {
            assertThat(new DateRange(YESTERDAY, TODAY).isRangeNow()).isTrue();
        }

        @Test
        @DisplayName("오늘이 시작 전이면 false")
        void nowBeforeStart_returnsFalse() {
            assertThat(new DateRange(TOMORROW, TOMORROW.plusDays(3)).isRangeNow())
                    .isFalse();
        }

        @Test
        @DisplayName("오늘이 종료 후이면 false")
        void nowAfterEnd_returnsFalse() {
            assertThat(new DateRange(YESTERDAY.minusDays(3), YESTERDAY).isRangeNow())
                    .isFalse();
        }

        @Test
        @DisplayName("시작일이 null이면 false")
        void startNull_returnsFalse() {
            assertThat(new DateRange(null, TOMORROW).isRangeNow()).isFalse();
        }

        @Test
        @DisplayName("종료일이 null이면 false")
        void endNull_returnsFalse() {
            assertThat(new DateRange(YESTERDAY, null).isRangeNow()).isFalse();
        }

        @Test
        @DisplayName("시작·종료 모두 null이면 false")
        void bothNull_returnsFalse() {
            assertThat(new DateRange(null, null).isRangeNow()).isFalse();
        }
    }

    @Nested
    @DisplayName("isAfterRange()")
    class IsAfterRange {

        @Test
        @DisplayName("종료일이 과거이면 이미 종료됐다")
        void endInPast_returnsTrue() {
            assertThat(new DateRange(YESTERDAY.minusDays(3), YESTERDAY).isAfterRange())
                    .isTrue();
        }

        @Test
        @DisplayName("종료일이 오늘이면 종료가 아니다(경계 포함)")
        void endToday_returnsFalse() {
            assertThat(new DateRange(YESTERDAY, TODAY).isAfterRange()).isFalse();
        }

        @Test
        @DisplayName("종료일이 미래이면 종료가 아니다")
        void endInFuture_returnsFalse() {
            assertThat(new DateRange(YESTERDAY, TOMORROW).isAfterRange()).isFalse();
        }

        @Test
        @DisplayName("종료일이 null이면 종료가 아니다")
        void endNull_returnsFalse() {
            assertThat(new DateRange(YESTERDAY, null).isAfterRange()).isFalse();
        }
    }
}
