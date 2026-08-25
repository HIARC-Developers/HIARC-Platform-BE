package com.hiarc.hiarc.domain.rating.application.support;

import static org.assertj.core.api.Assertions.assertThat;

import com.hiarc.hiarc.domain.rating.application.support.RatingCursorWindow.Window;
import java.time.Duration;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.List;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

/**
 * {@link RatingCursorWindow} 단위 테스트 — §3.3 구간 계산 규칙을 고정한다.
 *
 * <p>{@code now} 를 고정 상수로 주입해 시계 의존을 없앤다. 학기 시작일은 케이스마다 다르게 잡는다 — <b>학기 시작 클램프와 7일 상한이 둘 다 걸리는
 * 상황</b>을 구분해야 하기 때문이다(둘 중 늦은 쪽이 이긴다).
 */
class RatingCursorWindowTest {

    private static final ZoneOffset KST = ZoneOffset.ofHours(9);

    /** 2026-05-20 14:30 KST. 학기 중 임의 시각. */
    private static final OffsetDateTime NOW = OffsetDateTime.of(2026, 5, 20, 14, 30, 0, 0, KST);

    /** 3월 2일 개강 — NOW 기준 약 80일 전이라 7일 상한이 먼저 걸린다. */
    private static final LocalDate SEMESTER_START = LocalDate.of(2026, 3, 2);

    /** NOW 기준 3일 전 개강 — 학기 시작 클램프가 7일 상한보다 늦어 학기 시작이 이긴다. */
    private static final LocalDate RECENT_SEMESTER_START = LocalDate.of(2026, 5, 17);

    private static List<Window> windows(OffsetDateTime cursor, LocalDate semesterStart) {
        return RatingCursorWindow.windows(cursor, semesterStart, NOW);
    }

    /** 구간들이 빈틈·겹침 없이 이어지고 마지막이 정확히 {@code NOW} 에서 끝나는지. */
    private static void assertContiguousAndEndsAtNow(List<Window> result) {
        assertThat(result).isNotEmpty();
        for (int i = 0; i < result.size(); i++) {
            Window window = result.get(i);
            assertThat(window.from()).isBefore(window.to());
            assertThat(Duration.between(window.from(), window.to()))
                    .as("구간 하나는 1일을 넘을 수 없다 — 넘으면 가드가 422 를 던진다")
                    .isLessThanOrEqualTo(Duration.ofDays(1));
            if (i > 0) {
                assertThat(window.from())
                        .as("앞 구간의 to 와 다음 구간의 from 이 맞물려야 빠지는 시간이 없다")
                        .isEqualTo(result.get(i - 1).to());
            }
        }
        assertThat(result.getLast().to()).isEqualTo(NOW);
    }

    @Nested
    @DisplayName("① 커서 null — 아직 한 번도 집계하지 않은 회원")
    class NullCursor {

        @Test
        @DisplayName("학기 시작(자정)부터 잡는다")
        void startsAtSemesterStart() {
            List<Window> result = windows(null, RECENT_SEMESTER_START);

            assertThat(result.getFirst().from())
                    .isEqualTo(RECENT_SEMESTER_START.atStartOfDay().atOffset(KST));
            assertContiguousAndEndsAtNow(result);
        }

        @Test
        @DisplayName("학기가 오래전에 시작했으면 7일 상한이 먼저 걸린다")
        void clampedByBackfillLimit() {
            List<Window> result = windows(null, SEMESTER_START);

            assertThat(result).hasSize(RatingCursorWindow.MAX_BACKFILL_DAYS);
            assertThat(result.getFirst().from()).isEqualTo(NOW.minusDays(RatingCursorWindow.MAX_BACKFILL_DAYS));
        }
    }

    @Nested
    @DisplayName("② 커서가 학기 시작보다 이르다 — 복귀 회원")
    class CursorBeforeSemesterStart {

        @Test
        @DisplayName("학기 시작으로 클램프한다 — 학회원이 아니던 기간은 점수 대상이 아니다")
        void clampsToSemesterStart() {
            OffsetDateTime lastSemesterCursor = NOW.minusDays(200);

            List<Window> result = windows(lastSemesterCursor, RECENT_SEMESTER_START);

            assertThat(result.getFirst().from())
                    .as("200일 전 커서가 그대로 쓰이면 비활동 기간 전량이 복귀 첫 틱에 점수로 들어간다")
                    .isEqualTo(RECENT_SEMESTER_START.atStartOfDay().atOffset(KST));
            assertContiguousAndEndsAtNow(result);
        }

        @Test
        @DisplayName("학기 시작과 7일 상한이 모두 걸리면 늦은 쪽이 이긴다")
        void latestClampWins() {
            List<Window> result = windows(NOW.minusDays(200), SEMESTER_START);

            assertThat(result.getFirst().from())
                    .as("학기 시작(80일 전)보다 7일 상한이 늦다")
                    .isEqualTo(NOW.minusDays(RatingCursorWindow.MAX_BACKFILL_DAYS));
        }
    }

    @Nested
    @DisplayName("③④⑤ 커서 위치에 따른 구간 개수")
    class WindowCount {

        @Test
        @DisplayName("커서 = 15분 전 → 구간 1개 (정상 상태)")
        void fifteenMinutesAgo() {
            List<Window> result = windows(NOW.minusMinutes(15), SEMESTER_START);

            assertThat(result).hasSize(1);
            assertThat(result.getFirst().from()).isEqualTo(NOW.minusMinutes(15));
            assertThat(result.getFirst().to()).isEqualTo(NOW);
        }

        @Test
        @DisplayName("커서 = 3일 전 → 구간 3개")
        void threeDaysAgo() {
            List<Window> result = windows(NOW.minusDays(3), SEMESTER_START);

            assertThat(result).hasSize(3);
            assertThat(result.getFirst().from()).isEqualTo(NOW.minusDays(3));
            assertContiguousAndEndsAtNow(result);
        }

        @Test
        @DisplayName("커서 = 30일 전 → 구간 7개, 시작점은 now - 7일 (초과분은 버린다)")
        void thirtyDaysAgoIsCappedAtSeven() {
            List<Window> result = windows(NOW.minusDays(30), SEMESTER_START);

            assertThat(result).hasSize(RatingCursorWindow.MAX_BACKFILL_DAYS);
            assertThat(result.getFirst().from()).isEqualTo(NOW.minusDays(RatingCursorWindow.MAX_BACKFILL_DAYS));
            assertContiguousAndEndsAtNow(result);
        }

        @Test
        @DisplayName("커서 = 정확히 1일 전 → 구간 1개 (경계)")
        void exactlyOneDay() {
            List<Window> result = windows(NOW.minusDays(1), SEMESTER_START);

            assertThat(result).hasSize(1);
            assertThat(Duration.between(
                            result.getFirst().from(), result.getFirst().to()))
                    .as("가드는 정확히 1일인 구간을 통과시킨다 — 쪼갤 이유가 없다")
                    .isEqualTo(Duration.ofDays(1));
        }

        @Test
        @DisplayName("커서 = 1일 + 1분 전 → 구간 2개 (앞 1일 + 뒤 1분)")
        void justOverOneDay() {
            List<Window> result = windows(NOW.minusDays(1).minusMinutes(1), SEMESTER_START);

            assertThat(result).hasSize(2);
            assertThat(Duration.between(result.get(0).from(), result.get(0).to()))
                    .isEqualTo(Duration.ofDays(1));
            assertThat(Duration.between(result.get(1).from(), result.get(1).to()))
                    .isEqualTo(Duration.ofMinutes(1));
            assertContiguousAndEndsAtNow(result);
        }
    }

    @Nested
    @DisplayName("⑥ 호출할 것이 없는 경우 — 빈 목록")
    class NoWork {

        @Test
        @DisplayName("커서 = now 면 빈 목록")
        void cursorAtNow() {
            assertThat(windows(NOW, SEMESTER_START)).isEmpty();
        }

        @Test
        @DisplayName("커서가 now 보다 뒤면 빈 목록 — 역전 구간을 만들지 않는다")
        void cursorAfterNow() {
            assertThat(windows(NOW.plusMinutes(5), SEMESTER_START)).isEmpty();
        }

        @Test
        @DisplayName("학기가 아직 시작되지 않았으면 빈 목록")
        void semesterNotStartedYet() {
            assertThat(windows(null, LocalDate.of(2026, 9, 1))).isEmpty();
        }
    }

    @Nested
    @DisplayName("오프셋이 달라도 순간 기준으로 계산한다")
    class OffsetHandling {

        @Test
        @DisplayName("UTC 로 표현된 커서도 같은 결과를 낸다")
        void utcCursorIsEquivalent() {
            OffsetDateTime kstCursor = NOW.minusHours(3);
            OffsetDateTime utcCursor = kstCursor.withOffsetSameInstant(ZoneOffset.UTC);

            List<Window> fromKst = windows(kstCursor, SEMESTER_START);
            List<Window> fromUtc = windows(utcCursor, SEMESTER_START);

            assertThat(fromUtc).hasSameSizeAs(fromKst);
            assertThat(fromUtc.getFirst().from().toInstant())
                    .isEqualTo(fromKst.getFirst().from().toInstant());
        }
    }
}
