package com.hiarc.hiarc.domain.study.application;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.when;

import com.hiarc.hiarc.domain.member.dao.MemberV3Repository;
import com.hiarc.hiarc.domain.member.domain.MemberV3;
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
import com.hiarc.hiarc.domain.study.dto.request.CreateAssignmentRequest;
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
    private MemberV3Repository memberV3Repository;

    @Mock
    private SemesterRepository semesterRepository;

    @Mock
    private LectureRepository lectureRepository;

    @Mock
    private MemberUtil memberUtil;

    @Mock
    private StudyGroupRepository studyGroupRepository;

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
        @DisplayName("스터디가 없으면 STUDY_NOT_FOUND")
        void studyNotFound() {
            when(studyRepository.findById(STUDY_ID)).thenReturn(Optional.empty());

            assertThatThrownBy(() -> instructorStudyService.generateAttendanceCode(
                            STUDY_ID, ROUND, new RoundAttendanceRequest("123456")))
                    .isInstanceOf(GeneralException.class)
                    .extracting(e -> ((GeneralException) e).getCode())
                    .isEqualTo(ErrorStatus.STUDY_NOT_FOUND);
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
            MemberV3 member = MemberFixture.regular(MEMBER_ID);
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
            MemberV3 member = MemberFixture.regular(MEMBER_ID);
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
            when(memberUtil.getCurrentMemberIdOrThrow()).thenReturn(1L);
            when(studyRepository.findById(STUDY_ID)).thenReturn(Optional.of(study));
            when(lectureRepository.findByStudyAndRound(study, ROUND)).thenReturn(Optional.empty());

            assertThatThrownBy(() -> instructorStudyService.createOrUpdateAssignment(STUDY_ID, ROUND, null))
                    .isInstanceOf(GeneralException.class)
                    .extracting(e -> ((GeneralException) e).getCode())
                    .isEqualTo(ErrorStatus.STUDY_LECTURE_NOT_ASSIGNED);
        }

        @Test
        @DisplayName("과제가 없던 회차면 새로 만들어 붙인다 — 수정 가능 상태로 시작한다")
        void createsWhenAbsent() {
            Study study = StudyFixture.recruiting();
            Lecture lecture = lecture();
            when(memberUtil.getCurrentMemberIdOrThrow()).thenReturn(1L);
            when(studyRepository.findById(STUDY_ID)).thenReturn(Optional.of(study));
            when(lectureRepository.findByStudyAndRound(study, ROUND)).thenReturn(Optional.of(lecture));

            instructorStudyService.createOrUpdateAssignment(
                    STUDY_ID,
                    ROUND,
                    new CreateAssignmentRequest(AssignmentFixture.REQUIRED_URL, AssignmentFixture.PRACTICE_URL, 3));

            assertThat(lecture.getAssignment().getRequiredProblemUrl()).isEqualTo(AssignmentFixture.REQUIRED_URL);
            assertThat(lecture.getAssignment().getPracticeProblemUrl()).isEqualTo(AssignmentFixture.PRACTICE_URL);
            assertThat(lecture.getAssignment().isUpdatable()).isTrue();
        }

        /**
         * <b>기존 인스턴스를 갱신한다. 새 객체로 갈아 끼우지 않는다.</b>
         *
         * <p>갈아 끼우면 {@code isUpdatable} 이 조용히 {@code true} 로 되살아나서, 잠금 해제가 의도된 동작인지 사고인지 코드에서 구분되지
         * 않는다. 갱신과 명시적인 {@code openForUpdate()} 로 의도를 드러낸다.
         */
        @Test
        @DisplayName("이미 과제가 있으면 기존 인스턴스를 갱신한다")
        void updatesExistingInstance() {
            Study study = StudyFixture.recruiting();
            Lecture lecture = lecture();
            Assignment existing = AssignmentFixture.create();
            lecture.updateAssignment(existing);
            String newUrl = "https://www.acmicpc.net/workbook/view/42";
            when(memberUtil.getCurrentMemberIdOrThrow()).thenReturn(1L);
            when(studyRepository.findById(STUDY_ID)).thenReturn(Optional.of(study));
            when(lectureRepository.findByStudyAndRound(study, ROUND)).thenReturn(Optional.of(lecture));

            instructorStudyService.createOrUpdateAssignment(
                    STUDY_ID, ROUND, new CreateAssignmentRequest(newUrl, AssignmentFixture.PRACTICE_URL, 5));

            assertThat(lecture.getAssignment()).isSameAs(existing);
            assertThat(existing.getRequiredProblemUrl()).isEqualTo(newUrl);
            assertThat(existing.getMinProblemCount()).isEqualTo(5);
        }

        /**
         * 지금은 과제를 잠그는 코드가 없지만, 자동 채점이 있던 때 잠긴 과제가 운영 DB 에 남아 있다. 재등록이 그 잠금을 푸는 유일한 경로다.
         */
        @Test
        @DisplayName("예전에 잠긴 과제도 재등록할 수 있고, 재등록하면 잠금이 풀린다")
        void reRegisteringUnlocksAssignment() {
            Study study = StudyFixture.recruiting();
            Lecture lecture = lecture();
            Assignment locked = AssignmentFixture.locked();
            lecture.updateAssignment(locked);
            when(memberUtil.getCurrentMemberIdOrThrow()).thenReturn(1L);
            when(studyRepository.findById(STUDY_ID)).thenReturn(Optional.of(study));
            when(lectureRepository.findByStudyAndRound(study, ROUND)).thenReturn(Optional.of(lecture));

            instructorStudyService.createOrUpdateAssignment(
                    STUDY_ID,
                    ROUND,
                    new CreateAssignmentRequest(AssignmentFixture.REQUIRED_URL, AssignmentFixture.PRACTICE_URL, 3));

            assertThat(locked.isUpdatable()).isTrue();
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
