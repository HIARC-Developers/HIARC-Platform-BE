package com.hiarc.hiarc.domain.study.application;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.hiarc.hiarc.domain.study.dao.LectureRepository;
import com.hiarc.hiarc.domain.study.dao.StudentRepository;
import com.hiarc.hiarc.domain.study.domain.Lecture;
import com.hiarc.hiarc.domain.study.domain.Student;
import com.hiarc.hiarc.domain.study.domain.Study;
import com.hiarc.hiarc.global.common.apiPayload.code.status.ErrorStatus;
import com.hiarc.hiarc.global.common.exception.GeneralException;
import com.hiarc.hiarc.support.fixture.MemberFixture;
import com.hiarc.hiarc.support.fixture.StudyFixture;
import java.time.LocalDateTime;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

/** {@link LectureCommandService} 단위 테스트. */
@ExtendWith(MockitoExtension.class)
class LectureCommandServiceTest {

    @Mock
    private StudentRepository studentRepository;

    @Mock
    private LectureRepository lectureRepository;

    @InjectMocks
    private LectureCommandService lectureCommandService;

    private Study study;
    private Student student;

    @BeforeEach
    void setUp() {
        study = StudyFixture.inProgress();
        student = Student.createStudent(MemberFixture.regular(1L), study);
    }

    private Lecture lecture(Study study, int round) {
        return Lecture.create(
                round,
                true,
                round + "회차",
                LocalDateTime.now(),
                LocalDateTime.now().plusHours(2),
                study);
    }

    @Nested
    @DisplayName("deleteLecture()")
    class DeleteLecture {

        @Test
        @DisplayName("수강생 전원의 해당 회차 출석·과제 비트를 끄고 강의를 삭제한다")
        void clearsRoundStatusAndDeletes() {
            Lecture target = lecture(study, 3);
            student.updateAttendanceStatus(3, true);
            student.updateAssignmentStatus(3, true);
            when(studentRepository.findAllByStudy(study)).thenReturn(List.of(student));

            lectureCommandService.deleteLecture(target);

            assertThat(student.getAttendance().isActive(3)).isFalse();
            assertThat(student.getAssignment().isActive(3)).isFalse();
            verify(lectureRepository).delete(target);
        }
    }

    @Nested
    @DisplayName("moveWeeklyStatus() 가드절")
    class MoveWeeklyStatusGuards {

        @Test
        @DisplayName("강의가 null이면 STUDY_LECTURE_NOT_FOUND")
        void nullLecture_throws() {
            Lecture after = lecture(study, 5);

            assertThatThrownBy(() -> lectureCommandService.moveWeeklyStatus(null, after))
                    .isInstanceOf(GeneralException.class)
                    .extracting(e -> ((GeneralException) e).getCode())
                    .isEqualTo(ErrorStatus.STUDY_LECTURE_NOT_FOUND);
        }

        @Test
        @DisplayName("서로 다른 스터디의 강의면 STUDY_LECTURE_NOT_FOUND")
        void differentStudy_throws() {
            Lecture before = lecture(study, 2);
            Lecture after = lecture(StudyFixture.inProgress(), 5);

            assertThatThrownBy(() -> lectureCommandService.moveWeeklyStatus(before, after))
                    .isInstanceOf(GeneralException.class)
                    .extracting(e -> ((GeneralException) e).getCode())
                    .isEqualTo(ErrorStatus.STUDY_LECTURE_NOT_FOUND);
        }

        @Test
        @DisplayName("같은 강의면 STUDY_LECTURE_NOT_FOUND")
        void sameLecture_throws() {
            Lecture target = lecture(study, 2);

            assertThatThrownBy(() -> lectureCommandService.moveWeeklyStatus(target, target))
                    .isInstanceOf(GeneralException.class)
                    .extracting(e -> ((GeneralException) e).getCode())
                    .isEqualTo(ErrorStatus.STUDY_LECTURE_NOT_FOUND);
        }
    }

    @Nested
    @DisplayName("moveWeeklyStatus() 이동")
    class MoveWeeklyStatusMove {

        @Test
        @DisplayName("과제 비트는 이전 회차에서 새 회차로 이동한다")
        void movesAssignmentBit() {
            Lecture before = lecture(study, 2);
            Lecture after = lecture(study, 5);
            student.updateAssignmentStatus(2, true);
            when(studentRepository.findAllByStudy(study)).thenReturn(List.of(student));

            lectureCommandService.moveWeeklyStatus(before, after);

            assertThat(student.getAssignment().isActive(2)).isFalse();
            assertThat(student.getAssignment().isActive(5)).isTrue();
        }

        @Test
        @DisplayName("출석 비트도 이전 회차에서 새 회차로 이동한다")
        void movesAttendanceBit() {
            Lecture before = lecture(study, 2);
            Lecture after = lecture(study, 5);
            student.updateAttendanceStatus(2, true);
            when(studentRepository.findAllByStudy(study)).thenReturn(List.of(student));

            lectureCommandService.moveWeeklyStatus(before, after);

            assertThat(student.getAttendance().isActive(2)).isFalse();
            assertThat(student.getAttendance().isActive(5)).isTrue();
        }

        @Test
        @DisplayName("출석·과제 비트는 서로 섞이지 않고 각각 이동한다")
        void movesAttendanceAndAssignmentIndependently() {
            Lecture before = lecture(study, 2);
            Lecture after = lecture(study, 5);
            student.updateAssignmentStatus(2, true); // 과제만 true, 출석은 false
            when(studentRepository.findAllByStudy(study)).thenReturn(List.of(student));

            lectureCommandService.moveWeeklyStatus(before, after);

            assertThat(student.getAssignment().isActive(5)).isTrue();
            assertThat(student.getAttendance().isActive(5)).isFalse();
        }
    }
}
