package com.hiarc.hiarc.domain.semester.domain;

import static org.assertj.core.api.Assertions.assertThat;

import com.hiarc.hiarc.domain.common.status.ActiveStatus;
import java.time.LocalDate;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

class SemesterTest {

    @Nested
    @DisplayName("createNextSemester()")
    class CreateNextSemester {

        @Test
        @DisplayName("2학기 다음은 익년 1학기다")
        void secondToNextYearFirst() {
            Semester current = Semester.createSemester(2025, SemesterType.SECOND);

            Semester next = Semester.createNextSemester(current);

            assertThat(next.getSemesterYear()).isEqualTo(2026);
            assertThat(next.getSemesterType()).isEqualTo(SemesterType.FIRST);
        }

        @Test
        @DisplayName("1학기 다음은 같은 해 2학기다")
        void firstToSameYearSecond() {
            Semester current = Semester.createSemester(2025, SemesterType.FIRST);

            Semester next = Semester.createNextSemester(current);

            assertThat(next.getSemesterYear()).isEqualTo(2025);
            assertThat(next.getSemesterType()).isEqualTo(SemesterType.SECOND);
        }
    }

    @Nested
    @DisplayName("기간 계산")
    class DateRange {

        @Test
        @DisplayName("1학기 시작일은 3월 1일, 종료일은 8월 31일")
        void firstSemesterDates() {
            Semester semester = Semester.createSemester(2025, SemesterType.FIRST);

            assertThat(semester.getStartDate()).isEqualTo(LocalDate.of(2025, 3, 1));
            assertThat(semester.getEndDate()).isEqualTo(LocalDate.of(2025, 8, 31));
        }

        @Test
        @DisplayName("2학기 시작일은 9월 1일")
        void secondSemesterStart() {
            Semester semester = Semester.createSemester(2025, SemesterType.SECOND);

            assertThat(semester.getStartDate()).isEqualTo(LocalDate.of(2025, 9, 1));
        }

        @Test
        @DisplayName("2학기 종료일은 익년 2월 말이며, 윤년이면 2월 29일이다")
        void secondSemesterEndsLeapYear() {
            Semester semester = Semester.createSemester(2023, SemesterType.SECOND);

            assertThat(semester.getEndDate()).isEqualTo(LocalDate.of(2024, 2, 29));
        }

        @Test
        @DisplayName("2학기 종료일은 평년이면 2월 28일이다")
        void secondSemesterEndsNonLeapYear() {
            Semester semester = Semester.createSemester(2024, SemesterType.SECOND);

            assertThat(semester.getEndDate()).isEqualTo(LocalDate.of(2025, 2, 28));
        }
    }

    @Nested
    @DisplayName("상태 전이")
    class StatusTransition {

        @Test
        @DisplayName("prepare()는 상태를 PREPARING으로 바꾼다")
        void prepare() {
            Semester semester = Semester.createSemester(2025, SemesterType.FIRST);

            semester.prepare();

            assertThat(semester.getSemesterStatus()).isEqualTo(ActiveStatus.PREPARING);
        }
    }

    @Nested
    @DisplayName("getName()")
    class GetName {

        @Test
        @DisplayName("연도와 학기 유형으로 이름을 만든다")
        void formatsName() {
            assertThat(Semester.createSemester(2025, SemesterType.FIRST).getName())
                    .isEqualTo("2025-1학기");
        }

        @Test
        @DisplayName("연도/유형이 없으면 unknown")
        void unknownWhenMissing() {
            assertThat(Semester.createSemester(null, null).getName()).isEqualTo("unknown");
        }
    }
}
