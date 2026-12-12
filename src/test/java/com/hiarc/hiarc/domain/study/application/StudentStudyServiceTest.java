package com.hiarc.hiarc.domain.study.application;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.when;

import com.hiarc.hiarc.domain.announcement.dao.AnnouncementRepository;
import com.hiarc.hiarc.domain.common.dao.AttachmentRepository;
import com.hiarc.hiarc.domain.common.dao.ImageRepository;
import com.hiarc.hiarc.domain.member.dao.MemberV3Repository;
import com.hiarc.hiarc.domain.member.domain.MemberV3;
import com.hiarc.hiarc.domain.study.dao.LectureRepository;
import com.hiarc.hiarc.domain.study.dao.StudentRepository;
import com.hiarc.hiarc.domain.study.dao.StudyRepository;
import com.hiarc.hiarc.domain.study.domain.Lecture;
import com.hiarc.hiarc.domain.study.domain.Student;
import com.hiarc.hiarc.domain.study.domain.Study;
import com.hiarc.hiarc.domain.study.dto.request.RoundAttendanceRequest;
import com.hiarc.hiarc.global.aws.S3Service;
import com.hiarc.hiarc.global.common.apiPayload.code.status.ErrorStatus;
import com.hiarc.hiarc.global.common.exception.GeneralException;
import com.hiarc.hiarc.global.util.MemberUtil;
import com.hiarc.hiarc.support.fixture.MemberFixture;
import com.hiarc.hiarc.support.fixture.StudyFixture;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.util.ReflectionTestUtils;

/**
 * {@link StudentStudyService} 가드절 단위 테스트.
 *
 * <p>출석(코드/마감시간/번호 일치)·현재 출석 가능 강의·과제 조회 가드 위주. 강의의 출석 코드/마감시간은 정적 팩토리에 없으므로 필요 시
 * {@link ReflectionTestUtils} 로 주입한다.
 */
@ExtendWith(MockitoExtension.class)
class StudentStudyServiceTest {

    private static final Long STUDY_ID = 1L;
    private static final Integer ROUND = 1;

    @Mock
    private MemberV3Repository memberV3Repository;

    @Mock
    private StudyRepository studyRepository;

    @Mock
    private StudentRepository studentRepository;

    @Mock
    private LectureRepository lectureRepository;

    @Mock
    private AnnouncementRepository announcementRepository;

    @Mock
    private AttachmentRepository attachmentRepository;

    @Mock
    private ImageRepository imageRepository;

    @Mock
    private S3Service s3Service;

    @Mock
    private MemberUtil memberUtil;

    @InjectMocks
    private StudentStudyService studentStudyService;

    private Lecture freshLecture() {
        return Lecture.create(
                ROUND, true, "1회차", LocalDateTime.of(2025, 3, 1, 19, 0), LocalDateTime.of(2025, 3, 1, 21, 0), null);
    }

    @Nested
    @DisplayName("attendRound()")
    class AttendRound {

        @Test
        @DisplayName("로그인 회원이 없으면 JWT_TOKEN_MISSING")
        void noMember() {
            when(memberUtil.getCurrentMemberOrThrow()).thenThrow(new GeneralException(ErrorStatus.JWT_TOKEN_MISSING));

            assertThatThrownBy(() ->
                            studentStudyService.attendRound(STUDY_ID, ROUND, new RoundAttendanceRequest("123456")))
                    .isInstanceOf(GeneralException.class)
                    .extracting(e -> ((GeneralException) e).getCode())
                    .isEqualTo(ErrorStatus.JWT_TOKEN_MISSING);
        }

        @Test
        @DisplayName("스터디가 없으면 STUDY_NOT_FOUND")
        void studyNotFound() {
            when(memberUtil.getCurrentMemberOrThrow()).thenReturn(MemberFixture.regular(1L));
            when(studyRepository.findById(STUDY_ID)).thenReturn(Optional.empty());

            assertThatThrownBy(() ->
                            studentStudyService.attendRound(STUDY_ID, ROUND, new RoundAttendanceRequest("123456")))
                    .isInstanceOf(GeneralException.class)
                    .extracting(e -> ((GeneralException) e).getCode())
                    .isEqualTo(ErrorStatus.STUDY_NOT_FOUND);
        }

        @Test
        @DisplayName("수강생이 아니면 NOT_APPLIED_STUDY")
        void notMember() {
            MemberV3 member = MemberFixture.regular(1L);
            Study study = StudyFixture.recruiting();
            when(memberUtil.getCurrentMemberOrThrow()).thenReturn(member);
            when(studyRepository.findById(STUDY_ID)).thenReturn(Optional.of(study));
            when(studentRepository.findByMemberAndStudy(member, study)).thenReturn(Optional.empty());

            assertThatThrownBy(() ->
                            studentStudyService.attendRound(STUDY_ID, ROUND, new RoundAttendanceRequest("123456")))
                    .isInstanceOf(GeneralException.class)
                    .extracting(e -> ((GeneralException) e).getCode())
                    .isEqualTo(ErrorStatus.NOT_APPLIED_STUDY);
        }

        @Test
        @DisplayName("강의가 없으면 STUDY_LECTURE_NOT_FOUND")
        void lectureNotFound() {
            MemberV3 member = MemberFixture.regular(1L);
            Study study = StudyFixture.recruiting();
            when(memberUtil.getCurrentMemberOrThrow()).thenReturn(member);
            when(studyRepository.findById(STUDY_ID)).thenReturn(Optional.of(study));
            when(studentRepository.findByMemberAndStudy(member, study))
                    .thenReturn(Optional.of(Student.createStudent(member, study)));
            when(lectureRepository.findByStudyAndRound(study, ROUND)).thenReturn(Optional.empty());

            assertThatThrownBy(() ->
                            studentStudyService.attendRound(STUDY_ID, ROUND, new RoundAttendanceRequest("123456")))
                    .isInstanceOf(GeneralException.class)
                    .extracting(e -> ((GeneralException) e).getCode())
                    .isEqualTo(ErrorStatus.STUDY_LECTURE_NOT_FOUND);
        }

        @Test
        @DisplayName("출석 코드가 생성되지 않았으면 STUDY_LECTURE_NOT_ATTENDANCE")
        void attendanceNotStarted() {
            stubMemberStudyStudentLecture(freshLecture());

            assertThatThrownBy(() ->
                            studentStudyService.attendRound(STUDY_ID, ROUND, new RoundAttendanceRequest("123456")))
                    .isInstanceOf(GeneralException.class)
                    .extracting(e -> ((GeneralException) e).getCode())
                    .isEqualTo(ErrorStatus.STUDY_LECTURE_NOT_ATTENDANCE);
        }

        @Test
        @DisplayName("출석 마감 시간이 지났으면 STUDY_LECTURE_NOT_ATTENDANCE")
        void attendanceDeadlinePassed() {
            Lecture lecture = freshLecture();
            ReflectionTestUtils.setField(lecture, "attendanceCode", "123456");
            ReflectionTestUtils.setField(
                    lecture, "attendanceDeadline", LocalDateTime.now().minusMinutes(1));
            stubMemberStudyStudentLecture(lecture);

            assertThatThrownBy(() ->
                            studentStudyService.attendRound(STUDY_ID, ROUND, new RoundAttendanceRequest("123456")))
                    .isInstanceOf(GeneralException.class)
                    .extracting(e -> ((GeneralException) e).getCode())
                    .isEqualTo(ErrorStatus.STUDY_LECTURE_NOT_ATTENDANCE);
        }

        @Test
        @DisplayName("출석 번호가 틀리면 INVALID_ATTENDANCE_CODE")
        void wrongCode() {
            Lecture lecture = freshLecture();
            lecture.startAttendance(123456); // code "123456", deadline now+10분
            stubMemberStudyStudentLecture(lecture);

            assertThatThrownBy(() ->
                            studentStudyService.attendRound(STUDY_ID, ROUND, new RoundAttendanceRequest("000000")))
                    .isInstanceOf(GeneralException.class)
                    .extracting(e -> ((GeneralException) e).getCode())
                    .isEqualTo(ErrorStatus.INVALID_ATTENDANCE_CODE);
        }

        @Test
        @DisplayName("올바른 출석 번호면 출석이 반영된다")
        void success() {
            MemberV3 member = MemberFixture.regular(1L);
            Study study = StudyFixture.recruiting();
            Student student = Student.createStudent(member, study);
            Lecture lecture = freshLecture();
            lecture.startAttendance(123456);
            when(memberUtil.getCurrentMemberOrThrow()).thenReturn(member);
            when(studyRepository.findById(STUDY_ID)).thenReturn(Optional.of(study));
            when(studentRepository.findByMemberAndStudy(member, study)).thenReturn(Optional.of(student));
            when(lectureRepository.findByStudyAndRound(study, ROUND)).thenReturn(Optional.of(lecture));

            studentStudyService.attendRound(STUDY_ID, ROUND, new RoundAttendanceRequest("123456"));

            assertThat(student.getAttendance().isActive(ROUND)).isTrue();
        }

        private void stubMemberStudyStudentLecture(Lecture lecture) {
            MemberV3 member = MemberFixture.regular(1L);
            Study study = StudyFixture.recruiting();
            when(memberUtil.getCurrentMemberOrThrow()).thenReturn(member);
            when(studyRepository.findById(STUDY_ID)).thenReturn(Optional.of(study));
            when(studentRepository.findByMemberAndStudy(member, study))
                    .thenReturn(Optional.of(Student.createStudent(member, study)));
            when(lectureRepository.findByStudyAndRound(study, ROUND)).thenReturn(Optional.of(lecture));
        }
    }

    @Nested
    @DisplayName("findCurrentLectureForAttendance()")
    class FindCurrentLectureForAttendance {

        @Test
        @DisplayName("로그인 회원이 없으면 JWT_TOKEN_MISSING")
        void noMember() {
            when(memberUtil.getCurrentMemberOrThrow()).thenThrow(new GeneralException(ErrorStatus.JWT_TOKEN_MISSING));

            assertThatThrownBy(() -> studentStudyService.findCurrentLectureForAttendance())
                    .isInstanceOf(GeneralException.class)
                    .extracting(e -> ((GeneralException) e).getCode())
                    .isEqualTo(ErrorStatus.JWT_TOKEN_MISSING);
        }

        @Test
        @DisplayName("출석 가능한 강의가 없으면 NO_CURRENT_LECTURE_FOR_ATTENDANCE")
        void noCurrentLecture() {
            MemberV3 member = MemberFixture.regular(1L);
            when(memberUtil.getCurrentMemberOrThrow()).thenReturn(member);
            when(lectureRepository.findCurrentLecturesForAttendanceByMember(
                            org.mockito.ArgumentMatchers.eq(member), org.mockito.ArgumentMatchers.any()))
                    .thenReturn(List.of());

            assertThatThrownBy(() -> studentStudyService.findCurrentLectureForAttendance())
                    .isInstanceOf(GeneralException.class)
                    .extracting(e -> ((GeneralException) e).getCode())
                    .isEqualTo(ErrorStatus.NO_CURRENT_LECTURE_FOR_ATTENDANCE);
        }
    }

    @Nested
    @DisplayName("getRoundAssignment()")
    class GetRoundAssignment {

        @Test
        @DisplayName("로그인 회원이 없으면 JWT_TOKEN_MISSING")
        void noMember() {
            when(memberUtil.getCurrentMemberOrThrow()).thenThrow(new GeneralException(ErrorStatus.JWT_TOKEN_MISSING));

            assertThatThrownBy(() -> studentStudyService.getRoundAssignment(STUDY_ID, ROUND))
                    .isInstanceOf(GeneralException.class)
                    .extracting(e -> ((GeneralException) e).getCode())
                    .isEqualTo(ErrorStatus.JWT_TOKEN_MISSING);
        }

        @Test
        @DisplayName("스터디가 없으면 STUDY_NOT_FOUND")
        void studyNotFound() {
            when(memberUtil.getCurrentMemberOrThrow()).thenReturn(MemberFixture.regular(1L));
            when(studyRepository.findById(STUDY_ID)).thenReturn(Optional.empty());

            assertThatThrownBy(() -> studentStudyService.getRoundAssignment(STUDY_ID, ROUND))
                    .isInstanceOf(GeneralException.class)
                    .extracting(e -> ((GeneralException) e).getCode())
                    .isEqualTo(ErrorStatus.STUDY_NOT_FOUND);
        }

        @Test
        @DisplayName("강사/운영진/수강생이 아니면 NOT_APPLIED_STUDY")
        void notMember() {
            MemberV3 member = MemberFixture.regular(1L);
            Study study = StudyFixture.recruiting(); // 강사는 별도 인스턴스
            when(memberUtil.getCurrentMemberOrThrow()).thenReturn(member);
            when(studyRepository.findById(STUDY_ID)).thenReturn(Optional.of(study));
            when(studentRepository.findByMemberAndStudy(member, study)).thenReturn(Optional.empty());

            assertThatThrownBy(() -> studentStudyService.getRoundAssignment(STUDY_ID, ROUND))
                    .isInstanceOf(GeneralException.class)
                    .extracting(e -> ((GeneralException) e).getCode())
                    .isEqualTo(ErrorStatus.NOT_APPLIED_STUDY);
        }

        @Test
        @DisplayName("강사인데 강의가 없으면 STUDY_LECTURE_NOT_FOUND")
        void instructorLectureNotFound() {
            MemberV3 instructor = MemberFixture.instructor(1L);
            Study study = StudyFixture.withInstructor(instructor);
            when(memberUtil.getCurrentMemberOrThrow()).thenReturn(instructor);
            when(studyRepository.findById(STUDY_ID)).thenReturn(Optional.of(study));
            when(lectureRepository.findByStudyAndRound(study, ROUND)).thenReturn(Optional.empty());

            assertThatThrownBy(() -> studentStudyService.getRoundAssignment(STUDY_ID, ROUND))
                    .isInstanceOf(GeneralException.class)
                    .extracting(e -> ((GeneralException) e).getCode())
                    .isEqualTo(ErrorStatus.STUDY_LECTURE_NOT_FOUND);
        }

        @Test
        @DisplayName("과제가 없으면 STUDY_LECTURE_ASSIGNMENT_NOT_FOUND")
        void assignmentNotFound() {
            MemberV3 instructor = MemberFixture.instructor(1L);
            Study study = StudyFixture.withInstructor(instructor);
            when(memberUtil.getCurrentMemberOrThrow()).thenReturn(instructor);
            when(studyRepository.findById(STUDY_ID)).thenReturn(Optional.of(study));
            when(lectureRepository.findByStudyAndRound(study, ROUND)).thenReturn(Optional.of(freshLecture()));

            assertThatThrownBy(() -> studentStudyService.getRoundAssignment(STUDY_ID, ROUND))
                    .isInstanceOf(GeneralException.class)
                    .extracting(e -> ((GeneralException) e).getCode())
                    .isEqualTo(ErrorStatus.STUDY_LECTURE_ASSIGNMENT_NOT_FOUND);
        }
    }

    @Nested
    @DisplayName("getMyStudyDetail()")
    class GetMyStudyDetail {

        @Test
        @DisplayName("로그인 회원이 없으면 JWT_TOKEN_MISSING")
        void noMemberId() {
            when(memberUtil.getCurrentMemberIdOrThrow()).thenThrow(new GeneralException(ErrorStatus.JWT_TOKEN_MISSING));

            assertThatThrownBy(() -> studentStudyService.getMyStudyDetail(STUDY_ID))
                    .isInstanceOf(GeneralException.class)
                    .extracting(e -> ((GeneralException) e).getCode())
                    .isEqualTo(ErrorStatus.JWT_TOKEN_MISSING);
        }

        @Test
        @DisplayName("스터디에 참여하지 않았으면 NOT_APPLIED_STUDY")
        void notApplied() {
            MemberV3 member = MemberFixture.regular(1L);
            Study study = StudyFixture.recruiting();
            when(memberUtil.getCurrentMemberIdOrThrow()).thenReturn(1L);
            when(memberV3Repository.findById(1L)).thenReturn(Optional.of(member));
            when(studyRepository.findById(STUDY_ID)).thenReturn(Optional.of(study));
            when(studentRepository.findByMemberAndStudy(member, study)).thenReturn(Optional.empty());

            assertThatThrownBy(() -> studentStudyService.getMyStudyDetail(STUDY_ID))
                    .isInstanceOf(GeneralException.class)
                    .extracting(e -> ((GeneralException) e).getCode())
                    .isEqualTo(ErrorStatus.NOT_APPLIED_STUDY);
        }
    }
}
