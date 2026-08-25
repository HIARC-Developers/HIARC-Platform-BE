package com.hiarc.hiarc.domain.study.domain;

import static org.assertj.core.api.Assertions.assertThat;

import com.hiarc.hiarc.support.fixture.AssignmentFixture;
import java.time.LocalDateTime;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

/**
 * {@link Lecture} 엔티티 단위 테스트.
 *
 * <p>회차(강의) 생성·출석 코드·과제 존재/수정 가능 여부·부분 갱신 로직을 검증한다.
 */
class LectureTest {

    private static final LocalDateTime START = LocalDateTime.of(2025, 3, 1, 19, 0);
    private static final LocalDateTime END = LocalDateTime.of(2025, 3, 1, 21, 0);

    private Lecture newLecture() {
        return Lecture.create(1, true, "1회차", START, END, null);
    }

    @Nested
    @DisplayName("create()")
    class Create {

        @Test
        @DisplayName("생성 시 회차 정보와 기간이 설정된다")
        void createSetsFields() {
            Lecture lecture = newLecture();

            assertThat(lecture.getRound()).isEqualTo(1);
            assertThat(lecture.getIsPublic()).isTrue();
            assertThat(lecture.getTitle()).isEqualTo("1회차");
            assertThat(lecture.getDateTimeRange().getStartDateTime()).isEqualTo(START);
            assertThat(lecture.getDateTimeRange().getEndDateTime()).isEqualTo(END);
        }
    }

    @Nested
    @DisplayName("startAttendance()")
    class StartAttendance {

        @Test
        @DisplayName("출석 코드는 6자리로 zero-padding 되고 마감시각이 설정된다")
        void formatsCodeAndSetsDeadline() {
            Lecture lecture = newLecture();

            lecture.startAttendance(42);

            assertThat(lecture.getAttendanceCode()).isEqualTo("000042");
            assertThat(lecture.getAttendanceDeadline()).isAfter(LocalDateTime.now());
        }
    }

    @Nested
    @DisplayName("updateIsPublic()")
    class UpdateIsPublic {

        @Test
        @DisplayName("공개 여부를 변경할 수 있다")
        void updates() {
            Lecture lecture = newLecture();

            lecture.updateIsPublic(false);

            assertThat(lecture.getIsPublic()).isFalse();
        }
    }

    @Nested
    @DisplayName("과제(Assignment) 존재·수정 가능 여부")
    class AssignmentState {

        @Test
        @DisplayName("과제가 없으면 존재하지 않고, 수정 가능(생성 가능)으로 간주한다")
        void noAssignment() {
            Lecture lecture = newLecture();

            assertThat(lecture.isAssignmentExist()).isFalse();
            assertThat(lecture.isAssignmentUpdatable()).isTrue();
        }

        @Test
        @DisplayName("과제를 등록하면 존재하고, updatable=true면 수정 가능하다")
        void updatableAssignment() {
            Lecture lecture = newLecture();

            lecture.updateAssignment(AssignmentFixture.create());

            assertThat(lecture.isAssignmentExist()).isTrue();
            assertThat(lecture.isAssignmentUpdatable()).isTrue();
        }

        @Test
        @DisplayName("과제가 존재하고 lockUpdate()되면 수정 불가하다")
        void nonUpdatableAssignment() {
            Lecture lecture = newLecture();
            Assignment assignment = AssignmentFixture.create();
            assignment.lockUpdate();
            lecture.updateAssignment(assignment);

            assertThat(lecture.isAssignmentUpdatable()).isFalse();
        }

        @Test
        @DisplayName("잠긴 과제를 openForUpdate()하면 다시 수정 가능하다")
        void reopenAssignment() {
            Assignment assignment = AssignmentFixture.create();
            assignment.lockUpdate();

            assignment.openForUpdate();

            assertThat(assignment.isUpdatable()).isTrue();
        }

        @Test
        @DisplayName("과제를 제거하면 더 이상 존재하지 않는다")
        void removeAssignment() {
            Lecture lecture = newLecture();
            lecture.updateAssignment(AssignmentFixture.create());

            lecture.removeAssignment();

            assertThat(lecture.isAssignmentExist()).isFalse();
        }
    }

    @Nested
    @DisplayName("updateTitleAndDateTime() 부분 갱신")
    class UpdateTitleAndDateTime {

        @Test
        @DisplayName("모두 null이면 기존 값을 유지한다")
        void allNullKeepsValues() {
            Lecture lecture = newLecture();

            lecture.updateTitleAndDateTime(null, null, null);

            assertThat(lecture.getTitle()).isEqualTo("1회차");
            assertThat(lecture.getDateTimeRange().getStartDateTime()).isEqualTo(START);
            assertThat(lecture.getDateTimeRange().getEndDateTime()).isEqualTo(END);
        }

        @Test
        @DisplayName("제목만 주면 제목만 갱신되고 기간은 유지된다")
        void titleOnly() {
            Lecture lecture = newLecture();

            lecture.updateTitleAndDateTime("2회차", null, null);

            assertThat(lecture.getTitle()).isEqualTo("2회차");
            assertThat(lecture.getDateTimeRange().getStartDateTime()).isEqualTo(START);
            assertThat(lecture.getDateTimeRange().getEndDateTime()).isEqualTo(END);
        }

        @Test
        @DisplayName("시작시각만 주면 종료시각은 기존 값을 유지한다")
        void startOnlyKeepsEnd() {
            Lecture lecture = newLecture();
            LocalDateTime newStart = START.plusHours(1);

            lecture.updateTitleAndDateTime(null, newStart, null);

            assertThat(lecture.getDateTimeRange().getStartDateTime()).isEqualTo(newStart);
            assertThat(lecture.getDateTimeRange().getEndDateTime()).isEqualTo(END);
        }
    }

    @Nested
    @DisplayName("study 연관")
    class StudyAssociation {

        @Test
        @DisplayName("생성 시점에 소속 스터디가 확정된다")
        void studyFixedAtCreation() {
            Study study = Study.createStudy("스터디", null, null, null, null, null, null, null, null, null, null, null);

            Lecture lecture = Lecture.create(1, true, "1회차", START, END, study);

            assertThat(lecture.getStudy()).isSameAs(study);
        }
    }
}
