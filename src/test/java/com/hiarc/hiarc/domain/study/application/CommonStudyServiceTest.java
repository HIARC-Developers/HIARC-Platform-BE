package com.hiarc.hiarc.domain.study.application;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.hiarc.hiarc.domain.announcement.dao.AnnouncementRepository;
import com.hiarc.hiarc.domain.announcement.domain.Announcement;
import com.hiarc.hiarc.domain.announcement.domain.AnnouncementType;
import com.hiarc.hiarc.domain.common.dao.AttachmentRepository;
import com.hiarc.hiarc.domain.common.dao.ImageRepository;
import com.hiarc.hiarc.domain.member.dao.MemberRepository;
import com.hiarc.hiarc.domain.member.domain.Member;
import com.hiarc.hiarc.domain.semester.application.SemesterQueryService;
import com.hiarc.hiarc.domain.semester.domain.Semester;
import com.hiarc.hiarc.domain.study.dao.LectureRepository;
import com.hiarc.hiarc.domain.study.dao.StudentRepository;
import com.hiarc.hiarc.domain.study.dao.StudyRepository;
import com.hiarc.hiarc.domain.study.domain.Student;
import com.hiarc.hiarc.domain.study.domain.Study;
import com.hiarc.hiarc.global.aws.S3Service;
import com.hiarc.hiarc.global.common.apiPayload.code.status.ErrorStatus;
import com.hiarc.hiarc.global.common.exception.GeneralException;
import com.hiarc.hiarc.global.util.MemberUtil;
import com.hiarc.hiarc.support.fixture.MemberFixture;
import com.hiarc.hiarc.support.fixture.SemesterFixture;
import com.hiarc.hiarc.support.fixture.StudyFixture;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.data.domain.Pageable;

/**
 * {@link CommonStudyService} 조회·신청 가드절 단위 테스트.
 *
 * <p>리포지토리·유틸·외부 서비스를 전부 목킹하고, ErrorStatus 가드 경로 위주로 검증한다. strict stubbing 을 위해 각 테스트는 해당 경로에서만
 * 필요한 스터빙을 둔다.
 */
@ExtendWith(MockitoExtension.class)
class CommonStudyServiceTest {

    private static final Long STUDY_ID = 1L;
    private static final Long ANNOUNCEMENT_ID = 10L;

    @Mock
    private MemberRepository memberRepository;

    @Mock
    private StudyRepository studyRepository;

    @Mock
    private StudentRepository studentRepository;

    @Mock
    private SemesterQueryService semesterQueryService;

    @Mock
    private MemberUtil memberUtil;

    @Mock
    private ApplicationEventPublisher eventPublisher;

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

    @InjectMocks
    private CommonStudyService commonStudyService;

    @Nested
    @DisplayName("getPublicStudy()")
    class GetPublicStudy {

        @Test
        @DisplayName("현재 학기가 없으면 SEMESTER_NOT_FOUND")
        void noSemester_throws() {
            when(semesterQueryService.getCurrentSemester()).thenReturn(Optional.empty());

            assertThatThrownBy(() -> commonStudyService.getPublicStudy())
                    .isInstanceOf(GeneralException.class)
                    .extracting(e -> ((GeneralException) e).getCode())
                    .isEqualTo(ErrorStatus.SEMESTER_NOT_FOUND);
        }

        @Test
        @DisplayName("공개 스터디가 없으면 빈 목록")
        void noStudies_empty() {
            Semester semester = SemesterFixture.inProgress(1L);
            when(semesterQueryService.getCurrentSemester()).thenReturn(Optional.of(semester));
            when(studyRepository.findBySemester(semester)).thenReturn(List.of());
            when(memberUtil.getCurrentMember()).thenReturn(Optional.empty());

            assertThat(commonStudyService.getPublicStudy()).isEmpty();
        }
    }

    @Nested
    @DisplayName("getMyStudyInfo()")
    class GetMyStudyInfo {

        @Test
        @DisplayName("로그인 회원이 없으면 JWT_TOKEN_MISSING")
        void noMember_throws() {
            when(memberUtil.getCurrentMemberIdOrThrow()).thenThrow(new GeneralException(ErrorStatus.JWT_TOKEN_MISSING));

            assertThatThrownBy(() -> commonStudyService.getMyStudyInfo(true))
                    .isInstanceOf(GeneralException.class)
                    .extracting(e -> ((GeneralException) e).getCode())
                    .isEqualTo(ErrorStatus.JWT_TOKEN_MISSING);
        }

        @Test
        @DisplayName("현재 학기가 없으면 SEMESTER_NOT_FOUND")
        void noSemester_throws() {
            when(memberUtil.getCurrentMemberIdOrThrow()).thenReturn(1L);
            when(studentRepository.findByMemberId(1L)).thenReturn(List.of());
            when(studyRepository.findByInstructorId(1L)).thenReturn(List.of());
            when(semesterQueryService.getCurrentSemester()).thenReturn(Optional.empty());

            assertThatThrownBy(() -> commonStudyService.getMyStudyInfo(true))
                    .isInstanceOf(GeneralException.class)
                    .extracting(e -> ((GeneralException) e).getCode())
                    .isEqualTo(ErrorStatus.SEMESTER_NOT_FOUND);
        }
    }

    @Nested
    @DisplayName("getStudyDetail()")
    class GetStudyDetail {

        @Test
        @DisplayName("스터디가 없으면 STUDY_NOT_FOUND")
        void studyNotFound_throws() {
            when(studyRepository.findById(STUDY_ID)).thenReturn(Optional.empty());

            assertThatThrownBy(() -> commonStudyService.getStudyDetail(STUDY_ID))
                    .isInstanceOf(GeneralException.class)
                    .extracting(e -> ((GeneralException) e).getCode())
                    .isEqualTo(ErrorStatus.STUDY_NOT_FOUND);
        }

        @Test
        @DisplayName("비로그인 사용자가 준비중(PREPARING) 스터디를 조회하면 401 JWT_TOKEN_MISSING")
        void anonymousPreparingStudy_unauthorized() {
            when(studyRepository.findById(STUDY_ID)).thenReturn(Optional.of(StudyFixture.preparing()));
            when(memberUtil.getCurrentMember()).thenReturn(Optional.empty());

            assertThatThrownBy(() -> commonStudyService.getStudyDetail(STUDY_ID))
                    .isInstanceOf(GeneralException.class)
                    .extracting(e -> ((GeneralException) e).getCode())
                    .isEqualTo(ErrorStatus.JWT_TOKEN_MISSING);
        }

        @Test
        @DisplayName("로그인 사용자인데 현재 학기가 없으면 SEMESTER_NOT_FOUND")
        void loggedInNoSemester_throws() {
            when(studyRepository.findById(STUDY_ID)).thenReturn(Optional.of(StudyFixture.recruiting()));
            when(memberUtil.getCurrentMember()).thenReturn(Optional.of(MemberFixture.regular(1L)));
            when(semesterQueryService.getCurrentSemester()).thenReturn(Optional.empty());

            assertThatThrownBy(() -> commonStudyService.getStudyDetail(STUDY_ID))
                    .isInstanceOf(GeneralException.class)
                    .extracting(e -> ((GeneralException) e).getCode())
                    .isEqualTo(ErrorStatus.SEMESTER_NOT_FOUND);
        }
    }

    @Nested
    @DisplayName("applyToStudy()")
    class ApplyToStudy {

        @Test
        @DisplayName("스터디가 없으면 STUDY_NOT_FOUND")
        void studyNotFound_throws() {
            when(studyRepository.findById(STUDY_ID)).thenReturn(Optional.empty());

            assertThatThrownBy(() -> commonStudyService.applyToStudy(STUDY_ID))
                    .isInstanceOf(GeneralException.class)
                    .extracting(e -> ((GeneralException) e).getCode())
                    .isEqualTo(ErrorStatus.STUDY_NOT_FOUND);
        }

        @Test
        @DisplayName("모집중이 아니면 STUDY_NOT_RECRUITING")
        void notRecruiting_throws() {
            when(studyRepository.findById(STUDY_ID)).thenReturn(Optional.of(StudyFixture.closed()));

            assertThatThrownBy(() -> commonStudyService.applyToStudy(STUDY_ID))
                    .isInstanceOf(GeneralException.class)
                    .extracting(e -> ((GeneralException) e).getCode())
                    .isEqualTo(ErrorStatus.STUDY_NOT_RECRUITING);
        }

        @Test
        @DisplayName("로그인 회원이 없으면 JWT_TOKEN_MISSING")
        void noMemberId_throws() {
            when(studyRepository.findById(STUDY_ID)).thenReturn(Optional.of(StudyFixture.recruiting()));
            when(memberUtil.getCurrentMemberIdOrThrow()).thenThrow(new GeneralException(ErrorStatus.JWT_TOKEN_MISSING));

            assertThatThrownBy(() -> commonStudyService.applyToStudy(STUDY_ID))
                    .isInstanceOf(GeneralException.class)
                    .extracting(e -> ((GeneralException) e).getCode())
                    .isEqualTo(ErrorStatus.JWT_TOKEN_MISSING);
        }

        @Test
        @DisplayName("회원 엔티티를 찾을 수 없으면 MEMBER_NOT_FOUND")
        void memberEntityMissing_throws() {
            when(studyRepository.findById(STUDY_ID)).thenReturn(Optional.of(StudyFixture.recruiting()));
            when(memberUtil.getCurrentMemberIdOrThrow()).thenReturn(1L);
            when(memberRepository.findById(1L)).thenReturn(Optional.empty());

            assertThatThrownBy(() -> commonStudyService.applyToStudy(STUDY_ID))
                    .isInstanceOf(GeneralException.class)
                    .extracting(e -> ((GeneralException) e).getCode())
                    .isEqualTo(ErrorStatus.MEMBER_NOT_FOUND);
        }

        @Test
        @DisplayName("GUEST/ASSOCIATE 회원이면 STUDY_NOT_MEMBER")
        void guest_throws() {
            Member guest = MemberFixture.guest(1L);
            Study study = StudyFixture.recruiting();
            when(studyRepository.findById(STUDY_ID)).thenReturn(Optional.of(study));
            when(memberUtil.getCurrentMemberIdOrThrow()).thenReturn(1L);
            when(memberRepository.findById(1L)).thenReturn(Optional.of(guest));

            assertThatThrownBy(() -> commonStudyService.applyToStudy(STUDY_ID))
                    .isInstanceOf(GeneralException.class)
                    .extracting(e -> ((GeneralException) e).getCode())
                    .isEqualTo(ErrorStatus.STUDY_NOT_MEMBER);
        }

        @Test
        @DisplayName("이미 신청한 이력이 있으면 STUDY_APPLICATION_NOT_ALLOWED")
        void alreadyApplied_throws() {
            Member member = MemberFixture.regular(1L);
            Study study = StudyFixture.recruiting();
            when(studyRepository.findById(STUDY_ID)).thenReturn(Optional.of(study));
            when(memberUtil.getCurrentMemberIdOrThrow()).thenReturn(1L);
            when(memberRepository.findById(1L)).thenReturn(Optional.of(member));
            when(studentRepository.findByMemberAndStudy(member, study))
                    .thenReturn(Optional.of(Student.createStudent(member, study)));

            assertThatThrownBy(() -> commonStudyService.applyToStudy(STUDY_ID))
                    .isInstanceOf(GeneralException.class)
                    .extracting(e -> ((GeneralException) e).getCode())
                    .isEqualTo(ErrorStatus.STUDY_APPLICATION_NOT_ALLOWED);
        }

        @Test
        @DisplayName("정상 신청이면 학생으로 저장한다")
        void success_savesStudent() {
            Member member = MemberFixture.regular(1L);
            Study study = StudyFixture.recruiting();
            when(studyRepository.findById(STUDY_ID)).thenReturn(Optional.of(study));
            when(memberUtil.getCurrentMemberIdOrThrow()).thenReturn(1L);
            when(memberRepository.findById(1L)).thenReturn(Optional.of(member));
            when(studentRepository.findByMemberAndStudy(member, study)).thenReturn(Optional.empty());

            commonStudyService.applyToStudy(STUDY_ID);

            verify(studentRepository).save(any(Student.class));
        }
    }

    @Nested
    @DisplayName("단순 조회 가드")
    class SimpleQueryGuards {

        @Test
        @DisplayName("getAllLectures - 스터디가 없으면 STUDY_NOT_FOUND")
        void getAllLectures_studyNotFound() {
            when(studyRepository.findById(STUDY_ID)).thenReturn(Optional.empty());

            assertThatThrownBy(() -> commonStudyService.getAllLectures(STUDY_ID))
                    .isInstanceOf(GeneralException.class)
                    .extracting(e -> ((GeneralException) e).getCode())
                    .isEqualTo(ErrorStatus.STUDY_NOT_FOUND);
        }

        @Test
        @DisplayName("getAllStudyAnnouncements - 스터디가 없으면 STUDY_NOT_FOUND")
        void getAllStudyAnnouncements_studyNotFound() {
            when(studyRepository.findById(STUDY_ID)).thenReturn(Optional.empty());

            assertThatThrownBy(() -> commonStudyService.getAllStudyAnnouncements(STUDY_ID, Pageable.unpaged()))
                    .isInstanceOf(GeneralException.class)
                    .extracting(e -> ((GeneralException) e).getCode())
                    .isEqualTo(ErrorStatus.STUDY_NOT_FOUND);
        }
    }

    @Nested
    @DisplayName("getStudyAnnouncementDetail()")
    class GetStudyAnnouncementDetail {

        @Test
        @DisplayName("스터디가 없으면 STUDY_NOT_FOUND")
        void studyNotFound_throws() {
            when(studyRepository.findById(STUDY_ID)).thenReturn(Optional.empty());

            assertThatThrownBy(() -> commonStudyService.getStudyAnnouncementDetail(STUDY_ID, ANNOUNCEMENT_ID))
                    .isInstanceOf(GeneralException.class)
                    .extracting(e -> ((GeneralException) e).getCode())
                    .isEqualTo(ErrorStatus.STUDY_NOT_FOUND);
        }

        @Test
        @DisplayName("공지가 없으면 ANNOUNCEMENT_NOT_FOUND")
        void announcementNotFound_throws() {
            when(studyRepository.findById(STUDY_ID)).thenReturn(Optional.of(StudyFixture.recruiting()));
            when(announcementRepository.findById(ANNOUNCEMENT_ID)).thenReturn(Optional.empty());

            assertThatThrownBy(() -> commonStudyService.getStudyAnnouncementDetail(STUDY_ID, ANNOUNCEMENT_ID))
                    .isInstanceOf(GeneralException.class)
                    .extracting(e -> ((GeneralException) e).getCode())
                    .isEqualTo(ErrorStatus.ANNOUNCEMENT_NOT_FOUND);
        }

        @Test
        @DisplayName("공지가 다른 스터디 소속이면 ANNOUNCEMENT_NOT_FOUND")
        void announcementOfOtherStudy_throws() {
            Announcement announcement = mock(Announcement.class);
            when(studyRepository.findById(STUDY_ID)).thenReturn(Optional.of(StudyFixture.recruiting()));
            when(announcementRepository.findById(ANNOUNCEMENT_ID)).thenReturn(Optional.of(announcement));
            when(announcement.getStudy()).thenReturn(StudyFixture.withId(999L));

            assertThatThrownBy(() -> commonStudyService.getStudyAnnouncementDetail(STUDY_ID, ANNOUNCEMENT_ID))
                    .isInstanceOf(GeneralException.class)
                    .extracting(e -> ((GeneralException) e).getCode())
                    .isEqualTo(ErrorStatus.ANNOUNCEMENT_NOT_FOUND);
        }

        @Test
        @DisplayName("STUDY 타입 공지가 아니면 ANNOUNCEMENT_NOT_FOUND")
        void nonStudyTypeAnnouncement_throws() {
            Announcement announcement = mock(Announcement.class);
            when(studyRepository.findById(STUDY_ID)).thenReturn(Optional.of(StudyFixture.recruiting()));
            when(announcementRepository.findById(ANNOUNCEMENT_ID)).thenReturn(Optional.of(announcement));
            when(announcement.getStudy()).thenReturn(StudyFixture.withId(STUDY_ID));
            when(announcement.getAnnouncementType()).thenReturn(AnnouncementType.GENERAL);

            assertThatThrownBy(() -> commonStudyService.getStudyAnnouncementDetail(STUDY_ID, ANNOUNCEMENT_ID))
                    .isInstanceOf(GeneralException.class)
                    .extracting(e -> ((GeneralException) e).getCode())
                    .isEqualTo(ErrorStatus.ANNOUNCEMENT_NOT_FOUND);
        }
    }
}
