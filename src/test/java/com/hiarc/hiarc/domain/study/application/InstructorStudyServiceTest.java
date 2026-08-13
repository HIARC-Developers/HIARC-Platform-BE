package com.hiarc.hiarc.domain.study.application;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import com.hiarc.hiarc.domain.member.dao.MemberRepository;
import com.hiarc.hiarc.domain.member.domain.Member;
import com.hiarc.hiarc.domain.semester.dao.SemesterRepository;
import com.hiarc.hiarc.domain.study.dao.LectureRepository;
import com.hiarc.hiarc.domain.study.dao.StudentRepository;
import com.hiarc.hiarc.domain.study.dao.StudyGroupRepository;
import com.hiarc.hiarc.domain.study.dao.StudyRepository;
import com.hiarc.hiarc.domain.study.domain.Assignment;
import com.hiarc.hiarc.domain.study.domain.Lecture;
import com.hiarc.hiarc.domain.study.domain.Student;
import com.hiarc.hiarc.domain.study.domain.Study;
import com.hiarc.hiarc.domain.study.dto.request.CheckAttendanceRequest;
import com.hiarc.hiarc.domain.study.dto.request.RoundAttendanceRequest;
import com.hiarc.hiarc.global.common.apiPayload.code.status.ErrorStatus;
import com.hiarc.hiarc.global.common.exception.GeneralException;
import com.hiarc.hiarc.global.util.MemberUtil;
import com.hiarc.hiarc.support.fixture.AssignmentFixture;
import com.hiarc.hiarc.support.fixture.MemberFixture;
import com.hiarc.hiarc.support.fixture.StudyFixture;
import java.time.LocalDateTime;
import java.util.Optional;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

/**
 * {@link InstructorStudyService} 가드절 단위 테스트.
 *
 * <p>출석 코드 형식·회차 범위·강의/학생 조회 가드 위주. {@code @PreAuthorize} 는 단위 테스트(프록시 없음)에서 평가되지 않으므로 public 메서드를 직접
 * 호출한다.
 */
@ExtendWith(MockitoExtension.class)
class InstructorStudyServiceTest {

    private static final Long STUDY_ID = 1L;
    private static final Long MEMBER_ID = 5L;
    private static final Integer ROUND = 1;

    @Mock
    private StudyRepository studyRepository;

    @Mock
    private StudentRepository studentRepository;

    @Mock
    private MemberRepository memberRepository;

    @Mock
    private SemesterRepository semesterRepository;

    @Mock
    private LectureRepository lectureRepository;

    @Mock
    private MemberUtil memberUtil;

    @Mock
    private StudyGroupRepository studyGroupRepository;

    @Mock
    private StudyAsyncService studyAsyncService;

    @InjectMocks
    private InstructorStudyService instructorStudyService;

    private Lecture lecture() {
        return Lecture.create(
                ROUND, true, "1회차", LocalDateTime.of(2025, 3, 1, 19, 0), LocalDateTime.of(2025, 3, 1, 21, 0), null);
    }

    @Nested
    @DisplayName("generateAttendanceCode()")
    class GenerateAttendanceCode {

        @Test
        @DisplayName("스터디가 없으면 FORBIDDEN")
        void studyNotFound() {
            when(studyRepository.findById(STUDY_ID)).thenReturn(Optional.empty());

            assertThatThrownBy(() -> instructorStudyService.generateAttendanceCode(
                            STUDY_ID, ROUND, new RoundAttendanceRequest("123456")))
                    .isInstanceOf(GeneralException.class)
                    .extracting(e -> ((GeneralException) e).getCode())
                    .isEqualTo(ErrorStatus.FORBIDDEN);
        }

        @Test
        @DisplayName("강의가 없으면 STUDY_LECTURE_NOT_FOUND")
        void lectureNotFound() {
            Study study = StudyFixture.recruiting();
            when(studyRepository.findById(STUDY_ID)).thenReturn(Optional.of(study));
            when(lectureRepository.findByStudyAndRound(study, ROUND)).thenReturn(Optional.empty());

            assertThatThrownBy(() -> instructorStudyService.generateAttendanceCode(
                            STUDY_ID, ROUND, new RoundAttendanceRequest("123456")))
                    .isInstanceOf(GeneralException.class)
                    .extracting(e -> ((GeneralException) e).getCode())
                    .isEqualTo(ErrorStatus.STUDY_LECTURE_NOT_FOUND);
        }

        @Test
        @DisplayName("출석 코드가 숫자가 아니면 INVALID_ATTENDANCE_CODE_INSTRUCTOR")
        void nonNumericCode() {
            Study study = StudyFixture.recruiting();
            when(studyRepository.findById(STUDY_ID)).thenReturn(Optional.of(study));
            when(lectureRepository.findByStudyAndRound(study, ROUND)).thenReturn(Optional.of(lecture()));

            assertThatThrownBy(() -> instructorStudyService.generateAttendanceCode(
                            STUDY_ID, ROUND, new RoundAttendanceRequest("abc")))
                    .isInstanceOf(GeneralException.class)
                    .extracting(e -> ((GeneralException) e).getCode())
                    .isEqualTo(ErrorStatus.INVALID_ATTENDANCE_CODE_INSTRUCTOR);
        }

        @Test
        @DisplayName("출석 코드가 6자리 범위를 벗어나면 INVALID_ATTENDANCE_CODE_INSTRUCTOR")
        void outOfRangeCode() {
            Study study = StudyFixture.recruiting();
            when(studyRepository.findById(STUDY_ID)).thenReturn(Optional.of(study));
            when(lectureRepository.findByStudyAndRound(study, ROUND)).thenReturn(Optional.of(lecture()));

            assertThatThrownBy(() -> instructorStudyService.generateAttendanceCode(
                            STUDY_ID, ROUND, new RoundAttendanceRequest("1000000")))
                    .isInstanceOf(GeneralException.class)
                    .extracting(e -> ((GeneralException) e).getCode())
                    .isEqualTo(ErrorStatus.INVALID_ATTENDANCE_CODE_INSTRUCTOR);
        }

        @Test
        @DisplayName("유효한 코드면 강의에 출석 코드가 설정된다")
        void validCode_setsAttendanceCode() {
            Study study = StudyFixture.recruiting();
            Lecture lecture = lecture();
            when(studyRepository.findById(STUDY_ID)).thenReturn(Optional.of(study));
            when(lectureRepository.findByStudyAndRound(study, ROUND)).thenReturn(Optional.of(lecture));

            instructorStudyService.generateAttendanceCode(STUDY_ID, ROUND, new RoundAttendanceRequest("123456"));

            assertThat(lecture.getAttendanceCode()).isEqualTo("123456");
        }
    }

    @Nested
    @DisplayName("checkAttendance()")
    class CheckAttendance {

        @Test
        @DisplayName("학생이 없으면 STUDENT_NOT_FOUND")
        void studentNotFound() {
            when(studentRepository.findByStudyIdAndMemberId(STUDY_ID, MEMBER_ID))
                    .thenReturn(Optional.empty());

            assertThatThrownBy(() -> instructorStudyService.checkAttendance(
                            STUDY_ID, new CheckAttendanceRequest(MEMBER_ID, ROUND, true)))
                    .isInstanceOf(GeneralException.class)
                    .extracting(e -> ((GeneralException) e).getCode())
                    .isEqualTo(ErrorStatus.STUDENT_NOT_FOUND);
        }

        @Test
        @DisplayName("회차가 범위를 벗어나면 OUT_OF_RANGE_WEEK")
        void outOfRangeRound() {
            Member member = MemberFixture.regular(MEMBER_ID);
            Student student = Student.createStudent(member, StudyFixture.recruiting());
            when(studentRepository.findByStudyIdAndMemberId(STUDY_ID, MEMBER_ID))
                    .thenReturn(Optional.of(student));

            assertThatThrownBy(() -> instructorStudyService.checkAttendance(
                            STUDY_ID, new CheckAttendanceRequest(MEMBER_ID, 0, true)))
                    .isInstanceOf(GeneralException.class)
                    .extracting(e -> ((GeneralException) e).getCode())
                    .isEqualTo(ErrorStatus.OUT_OF_RANGE_WEEK);
        }

        @Test
        @DisplayName("정상 회차면 출석이 반영된다")
        void validRound_marksAttendance() {
            Member member = MemberFixture.regular(MEMBER_ID);
            Student student = Student.createStudent(member, StudyFixture.recruiting());
            when(studentRepository.findByStudyIdAndMemberId(STUDY_ID, MEMBER_ID))
                    .thenReturn(Optional.of(student));

            instructorStudyService.checkAttendance(STUDY_ID, new CheckAttendanceRequest(MEMBER_ID, ROUND, true));

            assertThat(student.getAttendance().isActive(ROUND)).isTrue();
        }
    }

    @Nested
    @DisplayName("createOrUpdateAssignment()")
    class CreateOrUpdateAssignment {

        @Test
        @DisplayName("강의가 없으면 STUDY_LECTURE_NOT_ASSIGNED")
        void lectureNotAssigned() {
            Study study = StudyFixture.recruiting();
            when(memberUtil.getCurrentMemberId()).thenReturn(Optional.of(1L));
            when(studyRepository.findById(STUDY_ID)).thenReturn(Optional.of(study));
            when(lectureRepository.findByStudyAndRound(study, ROUND)).thenReturn(Optional.empty());

            assertThatThrownBy(() -> instructorStudyService.createOrUpdateAssignment(STUDY_ID, ROUND, null))
                    .isInstanceOf(GeneralException.class)
                    .extracting(e -> ((GeneralException) e).getCode())
                    .isEqualTo(ErrorStatus.STUDY_LECTURE_NOT_ASSIGNED);
        }

        @Test
        @DisplayName("과제 수정이 불가한 강의면 STUDY_LECTURE_ASSIGNMENT_NOT_UPDATABLE")
        void assignmentNotUpdatable() {
            Study study = StudyFixture.recruiting();
            Lecture lecture = lecture();
            Assignment assignment = AssignmentFixture.locked();
            lecture.updateAssignment(assignment);
            when(memberUtil.getCurrentMemberId()).thenReturn(Optional.of(1L));
            when(studyRepository.findById(STUDY_ID)).thenReturn(Optional.of(study));
            when(lectureRepository.findByStudyAndRound(study, ROUND)).thenReturn(Optional.of(lecture));

            assertThatThrownBy(() -> instructorStudyService.createOrUpdateAssignment(STUDY_ID, ROUND, null))
                    .isInstanceOf(GeneralException.class)
                    .extracting(e -> ((GeneralException) e).getCode())
                    .isEqualTo(ErrorStatus.STUDY_LECTURE_ASSIGNMENT_NOT_UPDATABLE);
        }
    }

    @Nested
    @DisplayName("checkAssignmentStatus()")
    class CheckAssignmentStatus {

        @Test
        @DisplayName("과제가 등록돼 있지 않으면 STUDY_LECTURE_ASSIGNMENT_NOT_FOUND")
        void assignmentNotFound() {
            Study study = StudyFixture.recruiting();
            when(studyRepository.findById(STUDY_ID)).thenReturn(Optional.of(study));
            when(lectureRepository.findByStudyAndRound(study, ROUND)).thenReturn(Optional.of(lecture()));

            assertThatThrownBy(() -> instructorStudyService.checkAssignmentStatus(STUDY_ID, ROUND))
                    .isInstanceOf(GeneralException.class)
                    .extracting(e -> ((GeneralException) e).getCode())
                    .isEqualTo(ErrorStatus.STUDY_LECTURE_ASSIGNMENT_NOT_FOUND);
        }

        /**
         * V11 이전에 등록된 과제는 파싱된 과제 ID 가 없다(백필하지 않았다).
         *
         * <p>채점은 {@code @Async} 라 거기까지 흘려보내면 실패가 강사에게 돌아가지 않는다. 그래서 동기 구간에서 막는다 — 강사가 받는 400 이
         * "과제를 다시 등록하라"는 신호다.
         */
        @Test
        @DisplayName("파싱된 과제 ID 가 없는 과거 과제면 INVALID_ASSIGNMENT_URL 로 즉시 실패한다")
        void assignmentIdMissing() {
            Study study = StudyFixture.recruiting();
            Lecture lecture = lecture();
            lecture.updateAssignment(AssignmentFixture.withoutAssignmentIds());
            when(studyRepository.findById(STUDY_ID)).thenReturn(Optional.of(study));
            when(lectureRepository.findByStudyAndRound(study, ROUND)).thenReturn(Optional.of(lecture));

            assertThatThrownBy(() -> instructorStudyService.checkAssignmentStatus(STUDY_ID, ROUND))
                    .isInstanceOf(GeneralException.class)
                    .extracting(e -> ((GeneralException) e).getCode())
                    .isEqualTo(ErrorStatus.INVALID_ASSIGNMENT_URL);

            verifyNoInteractions(studyAsyncService);
        }

        @Test
        @DisplayName("정상 과제면 비동기 채점에 위임한다")
        void delegatesToAsyncService() {
            Study study = StudyFixture.recruiting();
            Lecture lecture = lecture();
            Assignment assignment = AssignmentFixture.create();
            lecture.updateAssignment(assignment);
            when(studyRepository.findById(STUDY_ID)).thenReturn(Optional.of(study));
            when(lectureRepository.findByStudyAndRound(study, ROUND)).thenReturn(Optional.of(lecture));

            instructorStudyService.checkAssignmentStatus(STUDY_ID, ROUND);

            verify(studyAsyncService).fetchAndProcessAssignments(ROUND, assignment, study);
        }
    }

    @Nested
    @DisplayName("withdrawStudent() / createStudyGroup()")
    class OtherGuards {

        @Test
        @DisplayName("withdrawStudent - 스터디가 없으면 STUDY_NOT_FOUND")
        void withdraw_studyNotFound() {
            when(studyRepository.findById(STUDY_ID)).thenReturn(Optional.empty());

            assertThatThrownBy(() -> instructorStudyService.withdrawStudent(STUDY_ID, MEMBER_ID))
                    .isInstanceOf(GeneralException.class)
                    .extracting(e -> ((GeneralException) e).getCode())
                    .isEqualTo(ErrorStatus.STUDY_NOT_FOUND);
        }

        @Test
        @DisplayName("withdrawStudent - 학생이 없으면 STUDENT_NOT_FOUND")
        void withdraw_studentNotFound() {
            when(studyRepository.findById(STUDY_ID)).thenReturn(Optional.of(StudyFixture.recruiting()));
            when(studentRepository.findByStudyIdAndMemberId(STUDY_ID, MEMBER_ID))
                    .thenReturn(Optional.empty());

            assertThatThrownBy(() -> instructorStudyService.withdrawStudent(STUDY_ID, MEMBER_ID))
                    .isInstanceOf(GeneralException.class)
                    .extracting(e -> ((GeneralException) e).getCode())
                    .isEqualTo(ErrorStatus.STUDENT_NOT_FOUND);
        }

        @Test
        @DisplayName("createStudyGroup - 조 스터디가 아니면 NOT_GROUP_STUDY")
        void createStudyGroup_notGroupStudy() {
            // recruiting 픽스처는 isGroupStudy=false → NOT_GROUP_STUDY 가드에서 request 사용 전 예외
            when(studyRepository.findById(STUDY_ID)).thenReturn(Optional.of(StudyFixture.recruiting()));

            assertThatThrownBy(() -> instructorStudyService.createStudyGroup(STUDY_ID, null))
                    .isInstanceOf(GeneralException.class)
                    .extracting(e -> ((GeneralException) e).getCode())
                    .isEqualTo(ErrorStatus.NOT_GROUP_STUDY);
        }
    }

    @Nested
    @DisplayName("getStudentStatus()")
    class GetStudentStatus {

        @Test
        @DisplayName("스터디가 없으면 STUDY_NOT_FOUND")
        void studyNotFound() {
            when(studyRepository.findById(STUDY_ID)).thenReturn(Optional.empty());

            assertThatThrownBy(() -> instructorStudyService.getStudentStatus(STUDY_ID, MEMBER_ID))
                    .isInstanceOf(GeneralException.class)
                    .extracting(e -> ((GeneralException) e).getCode())
                    .isEqualTo(ErrorStatus.STUDY_NOT_FOUND);
        }

        @Test
        @DisplayName("학생이 없으면 STUDENT_NOT_FOUND")
        void studentNotFound() {
            when(studyRepository.findById(STUDY_ID)).thenReturn(Optional.of(StudyFixture.recruiting()));
            when(studentRepository.findByStudyIdAndMemberId(STUDY_ID, MEMBER_ID))
                    .thenReturn(Optional.empty());

            assertThatThrownBy(() -> instructorStudyService.getStudentStatus(STUDY_ID, MEMBER_ID))
                    .isInstanceOf(GeneralException.class)
                    .extracting(e -> ((GeneralException) e).getCode())
                    .isEqualTo(ErrorStatus.STUDENT_NOT_FOUND);
        }
    }
}
