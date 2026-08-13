package com.hiarc.hiarc.domain.announcement.application;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.hiarc.hiarc.domain.announcement.dao.AnnouncementRepository;
import com.hiarc.hiarc.domain.announcement.domain.Announcement;
import com.hiarc.hiarc.domain.announcement.domain.AnnouncementType;
import com.hiarc.hiarc.domain.announcement.dto.request.AnnouncementCreateRequest;
import com.hiarc.hiarc.domain.announcement.dto.request.AnnouncementUpdateRequest;
import com.hiarc.hiarc.domain.common.dao.AttachmentRepository;
import com.hiarc.hiarc.domain.common.dao.ImageRepository;
import com.hiarc.hiarc.domain.member.dao.MemberRepository;
import com.hiarc.hiarc.domain.member.domain.Member;
import com.hiarc.hiarc.domain.semester.application.SemesterQueryService;
import com.hiarc.hiarc.domain.semester.domain.Semester;
import com.hiarc.hiarc.domain.study.application.LectureCommandService;
import com.hiarc.hiarc.domain.study.dao.LectureRepository;
import com.hiarc.hiarc.domain.study.dao.StudyRepository;
import com.hiarc.hiarc.domain.study.domain.Lecture;
import com.hiarc.hiarc.domain.study.domain.Study;
import com.hiarc.hiarc.global.aws.S3Service;
import com.hiarc.hiarc.global.common.apiPayload.code.status.ErrorStatus;
import com.hiarc.hiarc.global.common.exception.GeneralException;
import com.hiarc.hiarc.global.util.MemberUtil;
import com.hiarc.hiarc.support.fixture.MemberFixture;
import com.hiarc.hiarc.support.fixture.SemesterFixture;
import com.hiarc.hiarc.support.fixture.StudyFixture;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InOrder;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.Mockito;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.util.ReflectionTestUtils;

/**
 * {@link AdminAnnounceService} 의 <b>회차(Lecture) 생명주기 특성화 테스트</b>.
 *
 * <p>M0(회차 소유권을 announcement → study 도메인으로 이관)의 안전망이다. 여기 고정된 것은 "바람직한 동작"이 아니라
 * <b>이관 전 현재 동작</b>이며, M0-4 위임 전환 후에도 <b>이 파일을 수정하지 않고</b> 통과해야 한다. 통과하지 않으면 이관이 동작을 바꾼 것이다.
 *
 * <p>회차를 만드는 컨트롤러는 없다 — 회차는 STUDY 타입 공지를 {@code lectureRound} 와 함께 생성/수정할 때만 만들어진다.
 */
@ExtendWith(MockitoExtension.class)
class AdminAnnounceServiceLectureTest {

    private static final Long AUTHOR_ID = 1L;

    @Mock
    private AnnouncementRepository announcementRepository;

    @Mock
    private ImageRepository imageRepository;

    @Mock
    private AttachmentRepository attachmentRepository;

    @Mock
    private S3Service s3Service;

    @Mock
    private MemberUtil memberUtil;

    @Mock
    private MemberRepository memberRepository;

    @Mock
    private StudyRepository studyRepository;

    @Mock
    private LectureRepository lectureRepository;

    @Mock
    private SemesterQueryService semesterQueryService;

    @Mock
    private LectureCommandService lectureCommandService;

    @InjectMocks
    private AdminAnnounceService adminAnnounceService;

    private Member author;
    private Semester semester;
    private Study study;

    @BeforeEach
    void setUp() {
        author = MemberFixture.admin(AUTHOR_ID);
        semester = SemesterFixture.inProgress(1L);
        study = studyWithId(10L);
    }

    private Study studyWithId(Long id) {
        Study created = StudyFixture.withInstructorAndSemester(MemberFixture.instructor(2L), semester);
        ReflectionTestUtils.setField(created, "id", id);
        return created;
    }

    private void stubCurrentAuthor() {
        when(memberUtil.getCurrentMemberId()).thenReturn(Optional.of(AUTHOR_ID));
        when(memberRepository.findById(AUTHOR_ID)).thenReturn(Optional.of(author));
    }

    /** 감사 필드는 JPA 리스너가 채우므로 단위 테스트에서는 저장 시점에 직접 심어 준다 ({@code from()} 이 {@code createdBy} 를 읽는다). */
    private void stubAnnouncementSaveWithAuditing() {
        when(announcementRepository.save(any(Announcement.class))).thenAnswer(invocation -> {
            Announcement saved = invocation.getArgument(0);
            ReflectionTestUtils.setField(saved, "createdBy", author);
            return saved;
        });
    }

    private Lecture lecture(Study owner, int round) {
        return Lecture.create(
                round,
                true,
                round + "회차",
                LocalDateTime.of(2025, 4, 1, 19, 0),
                LocalDateTime.of(2025, 4, 1, 21, 0),
                owner);
    }

    private Announcement persistedAnnouncement(Announcement announcement, Long id) {
        ReflectionTestUtils.setField(announcement, "id", id);
        ReflectionTestUtils.setField(announcement, "createdBy", author);
        ReflectionTestUtils.setField(announcement, "createdAt", LocalDateTime.of(2025, 4, 1, 12, 0));
        return announcement;
    }

    private AnnouncementCreateRequest createRequest(
            AnnouncementType type, Long studyId, Integer lectureRound, String title) {
        return new AnnouncementCreateRequest(
                title,
                "홍익대 T동",
                LocalDateTime.of(2025, 4, 1, 19, 0),
                LocalDateTime.of(2025, 4, 1, 21, 0),
                "본문",
                type,
                null,
                null,
                null,
                true,
                studyId,
                lectureRound,
                null,
                null);
    }

    private AnnouncementUpdateRequest updateRequest(
            AnnouncementType type, Long studyId, Integer lectureRound, String title) {
        return new AnnouncementUpdateRequest(
                title, null, null, null, null, type, null, null, null, null, studyId, lectureRound, null, null);
    }

    @Nested
    @DisplayName("createAnnouncement() — 회차 생성")
    class CreateAnnouncement {

        @BeforeEach
        void stubAuthor() {
            stubCurrentAuthor();
            when(semesterQueryService.getCurrentSemester()).thenReturn(Optional.of(semester));
        }

        @Test
        @DisplayName("① STUDY 공지에 lectureRound 가 있으면 Lecture 를 만들어 저장하고 공지에 연결한다")
        void createsLectureForStudyAnnouncementWithRound() {
            when(studyRepository.findById(10L)).thenReturn(Optional.of(study));
            when(lectureRepository.findByStudyAndRound(study, 3)).thenReturn(Optional.empty());
            stubAnnouncementSaveWithAuditing();

            adminAnnounceService.createAnnouncement(createRequest(AnnouncementType.STUDY, 10L, 3, "3주차 모임"));

            ArgumentCaptor<Lecture> lectureCaptor = ArgumentCaptor.forClass(Lecture.class);
            verify(lectureRepository).save(lectureCaptor.capture());
            Lecture created = lectureCaptor.getValue();
            assertThat(created.getRound()).isEqualTo(3);
            assertThat(created.getTitle()).isEqualTo("3주차 모임");
            assertThat(created.getIsPublic()).isTrue();
            assertThat(created.getStudy()).isSameAs(study);

            ArgumentCaptor<Announcement> announcementCaptor = ArgumentCaptor.forClass(Announcement.class);
            verify(announcementRepository).save(announcementCaptor.capture());
            Announcement announcement = announcementCaptor.getValue();
            assertThat(announcement.isLectureAnnouncement()).isTrue();
            assertThat(announcement.getLecture()).isSameAs(created);
            // 스터디 공지의 학기는 요청 시점 학기가 아니라 스터디 학기로 강제된다
            assertThat(announcement.getSemester()).isSameAs(semester);
        }

        @Test
        @DisplayName("② 같은 스터디에 같은 회차가 이미 있으면 STUDY_LECTURE_ALREADY_EXISTS")
        void duplicateRoundThrows() {
            when(studyRepository.findById(10L)).thenReturn(Optional.of(study));
            when(lectureRepository.findByStudyAndRound(study, 3)).thenReturn(Optional.of(lecture(study, 3)));

            assertThatThrownBy(() -> adminAnnounceService.createAnnouncement(
                            createRequest(AnnouncementType.STUDY, 10L, 3, "3주차 모임")))
                    .isInstanceOf(GeneralException.class)
                    .extracting(e -> ((GeneralException) e).getCode())
                    .isEqualTo(ErrorStatus.STUDY_LECTURE_ALREADY_EXISTS);

            verify(lectureRepository, never()).save(any());
            verify(announcementRepository, never()).save(any());
        }

        @Test
        @DisplayName("lectureRound 가 없으면 회차를 만들지 않는다 (스터디 일반 공지)")
        void noRoundCreatesNoLecture() {
            when(studyRepository.findById(10L)).thenReturn(Optional.of(study));
            stubAnnouncementSaveWithAuditing();

            adminAnnounceService.createAnnouncement(createRequest(AnnouncementType.STUDY, 10L, null, "공지"));

            verify(lectureRepository, never()).save(any());
            ArgumentCaptor<Announcement> captor = ArgumentCaptor.forClass(Announcement.class);
            verify(announcementRepository).save(captor.capture());
            assertThat(captor.getValue().isStudyAnnouncement()).isTrue();
            assertThat(captor.getValue().isLectureAnnouncement()).isFalse();
        }

        @Test
        @DisplayName("STUDY 공지인데 studyId 가 없으면 STUDY_NOT_ASSIGNED")
        void studyAnnouncementWithoutStudyIdThrows() {
            assertThatThrownBy(() -> adminAnnounceService.createAnnouncement(
                            createRequest(AnnouncementType.STUDY, null, 1, "x")))
                    .isInstanceOf(GeneralException.class)
                    .extracting(e -> ((GeneralException) e).getCode())
                    .isEqualTo(ErrorStatus.STUDY_NOT_ASSIGNED);
        }
    }

    @Nested
    @DisplayName("updateAnnouncement() — 회차 전이")
    class UpdateAnnouncement {

        @BeforeEach
        void stubAuthor() {
            stubCurrentAuthor();
        }

        private Announcement lectureAnnouncement(Study owner, Lecture lecture) {
            return persistedAnnouncement(
                    Announcement.createLectureAnnouncement(
                            lecture.getTitle(), null, null, null, "본문", true, semester, owner, lecture),
                    100L);
        }

        private Announcement studyAnnouncement(Study owner) {
            return persistedAnnouncement(
                    Announcement.createStudyAnnouncement("스터디 공지", null, null, null, "본문", true, semester, owner),
                    100L);
        }

        @Test
        @DisplayName("③ 회차 공지 → 스터디 일반 공지: 회차를 삭제한다")
        void lectureToPlainStudyAnnouncementDeletesLecture() {
            Lecture existing = lecture(study, 2);
            Announcement announcement = lectureAnnouncement(study, existing);
            when(announcementRepository.findById(100L)).thenReturn(Optional.of(announcement));

            adminAnnounceService.updateAnnouncement(100L, updateRequest(AnnouncementType.STUDY, null, null, null));

            verify(lectureCommandService).deleteLecture(existing);
            verify(lectureRepository, never()).save(any());
            // 현재 동작 고정: 회차를 삭제해도 공지의 lecture 참조는 그대로 남는다 (M0 이관은 이 동작을 바꾸지 않는다)
            assertThat(announcement.getLecture()).isSameAs(existing);
        }

        @Test
        @DisplayName("④ 회차 번호 변경: 새 회차를 만들고 비트를 옮긴 뒤 옛 회차를 지운다")
        void roundChangeMovesWeeklyStatus() {
            Lecture existing = lecture(study, 2);
            Announcement announcement = lectureAnnouncement(study, existing);
            when(announcementRepository.findById(100L)).thenReturn(Optional.of(announcement));
            when(lectureRepository.findByStudyAndRound(study, 5)).thenReturn(Optional.empty());

            adminAnnounceService.updateAnnouncement(100L, updateRequest(AnnouncementType.STUDY, null, 5, null));

            ArgumentCaptor<Lecture> captor = ArgumentCaptor.forClass(Lecture.class);
            verify(lectureRepository).save(captor.capture());
            Lecture created = captor.getValue();
            assertThat(created.getRound()).isEqualTo(5);
            assertThat(created.getStudy()).isSameAs(study);

            InOrder inOrder = Mockito.inOrder(lectureCommandService);
            inOrder.verify(lectureCommandService).moveWeeklyStatus(existing, created);
            inOrder.verify(lectureCommandService).deleteLecture(existing);

            assertThat(announcement.getLecture()).isSameAs(created);
        }

        @Test
        @DisplayName("④-b 회차 번호를 이미 존재하는 회차로 바꾸면 STUDY_LECTURE_ALREADY_EXISTS")
        void roundChangeToExistingRoundThrows() {
            Lecture existing = lecture(study, 2);
            Announcement announcement = lectureAnnouncement(study, existing);
            when(announcementRepository.findById(100L)).thenReturn(Optional.of(announcement));
            when(lectureRepository.findByStudyAndRound(study, 5)).thenReturn(Optional.of(lecture(study, 5)));

            assertThatThrownBy(() -> adminAnnounceService.updateAnnouncement(
                            100L, updateRequest(AnnouncementType.STUDY, null, 5, null)))
                    .isInstanceOf(GeneralException.class)
                    .extracting(e -> ((GeneralException) e).getCode())
                    .isEqualTo(ErrorStatus.STUDY_LECTURE_ALREADY_EXISTS);

            verify(lectureCommandService, never()).moveWeeklyStatus(any(), any());
            verify(lectureCommandService, never()).deleteLecture(any());
        }

        @Test
        @DisplayName("회차 번호가 그대로면 회차를 건드리지 않는다")
        void sameRoundKeepsLecture() {
            Lecture existing = lecture(study, 2);
            Announcement announcement = lectureAnnouncement(study, existing);
            when(announcementRepository.findById(100L)).thenReturn(Optional.of(announcement));

            adminAnnounceService.updateAnnouncement(100L, updateRequest(AnnouncementType.STUDY, null, 2, "제목 변경"));

            verify(lectureRepository, never()).save(any());
            verify(lectureCommandService, never()).deleteLecture(any());
            assertThat(announcement.getLecture()).isSameAs(existing);
            // 현재 동작 고정: 공지 제목이 바뀌어도 회차 메타(title)는 따라가지 않는다
            assertThat(existing.getTitle()).isEqualTo("2회차");
            assertThat(announcement.getTitle()).isEqualTo("제목 변경");
        }

        @Test
        @DisplayName("스터디 일반 공지 → 회차 공지: 회차를 새로 만든다")
        void plainStudyAnnouncementToLectureCreatesLecture() {
            Announcement announcement = studyAnnouncement(study);
            when(announcementRepository.findById(100L)).thenReturn(Optional.of(announcement));
            when(lectureRepository.findByStudyAndRound(study, 1)).thenReturn(Optional.empty());

            adminAnnounceService.updateAnnouncement(100L, updateRequest(AnnouncementType.STUDY, null, 1, null));

            ArgumentCaptor<Lecture> captor = ArgumentCaptor.forClass(Lecture.class);
            verify(lectureRepository).save(captor.capture());
            assertThat(captor.getValue().getRound()).isEqualTo(1);
            assertThat(announcement.getLecture()).isSameAs(captor.getValue());
        }

        @Test
        @DisplayName("⑥ STUDY → 비STUDY 전환(스터디 참조 유지): 회차만 삭제되고 study 참조는 남는다")
        void studyToNonStudyKeepingSameStudyDeletesLectureOnly() {
            Lecture existing = lecture(study, 2);
            Announcement announcement = lectureAnnouncement(study, existing);
            when(announcementRepository.findById(100L)).thenReturn(Optional.of(announcement));
            when(semesterQueryService.findSemesterFrom(any())).thenReturn(Optional.of(semester));

            adminAnnounceService.updateAnnouncement(100L, updateRequest(AnnouncementType.GENERAL, null, null, null));

            verify(memberUtil).validateAdmin(author);
            verify(lectureCommandService).deleteLecture(existing);
            assertThat(announcement.getAnnouncementType()).isEqualTo(AnnouncementType.GENERAL);
            // 현재 동작 고정: studyId 를 주지 않으면 requestStudy 가 기존 study 와 같아 study 참조가 유지된다
            assertThat(announcement.getStudy()).isSameAs(study);
        }

        @Test
        @DisplayName("⑥-b STUDY → 비STUDY 전환(다른 studyId 지정): 회차 삭제 + study 참조 해제")
        void studyToNonStudyWithDifferentStudyClearsStudy() {
            Lecture existing = lecture(study, 2);
            Announcement announcement = lectureAnnouncement(study, existing);
            Study other = studyWithId(20L);
            when(announcementRepository.findById(100L)).thenReturn(Optional.of(announcement));
            when(studyRepository.findById(20L)).thenReturn(Optional.of(other));
            when(semesterQueryService.findSemesterFrom(any())).thenReturn(Optional.of(semester));

            adminAnnounceService.updateAnnouncement(100L, updateRequest(AnnouncementType.GENERAL, 20L, null, null));

            // 현재 동작 고정: AdminAnnounceService:312 가 isLectureAnnouncement() 검사보다 먼저 updateStudy(null) 을 호출해
            // isStudyAnnouncement() 이 false 가 되고, 결과적으로 회차 삭제 분기(:313-315)에 절대 들어가지 못한다.
            // → 옛 회차가 고아로 남는다. M0 은 순수 이관이므로 이 동작을 그대로 옮긴다.
            verify(lectureCommandService, never()).deleteLecture(any());
            verify(lectureRepository, never()).save(any());
            assertThat(announcement.getStudy()).isNull();
            assertThat(announcement.getLecture()).isSameAs(existing);
            assertThat(announcement.getAnnouncementType()).isEqualTo(AnnouncementType.GENERAL);
        }

        @Test
        @DisplayName("⑦ 스터디 교체: 새 스터디에 회차를 새로 만든다 (옛 회차는 삭제되지 않고 고아로 남는다)")
        void studySwapRecreatesLecture() {
            Lecture existing = lecture(study, 2);
            Announcement announcement = lectureAnnouncement(study, existing);
            Study other = studyWithId(20L);
            when(announcementRepository.findById(100L)).thenReturn(Optional.of(announcement));
            when(studyRepository.findById(20L)).thenReturn(Optional.of(other));

            adminAnnounceService.updateAnnouncement(100L, updateRequest(AnnouncementType.STUDY, 20L, 4, null));

            // ⑥-b 와 같은 원인(:312 의 선행 updateStudy(null))으로 옛 회차 삭제 분기에 들어가지 못한다 — 현재 동작 고정
            verify(lectureCommandService, never()).deleteLecture(any());
            verify(lectureCommandService, never()).moveWeeklyStatus(any(), any());

            ArgumentCaptor<Lecture> captor = ArgumentCaptor.forClass(Lecture.class);
            verify(lectureRepository).save(captor.capture());
            Lecture created = captor.getValue();
            assertThat(created.getRound()).isEqualTo(4);
            assertThat(created.getStudy()).isSameAs(other);
            assertThat(announcement.getStudy()).isSameAs(other);
            assertThat(announcement.getLecture()).isSameAs(created);
            // 현재 동작 고정: 스터디 교체 경로는 대상 스터디의 회차 중복을 검사하지 않는다
            verify(lectureRepository, never()).findByStudyAndRound(other, 4);
        }

        @Test
        @DisplayName("lectureRound 가 있는데 타입이 STUDY 가 아니면 STUDY_NOT_ASSIGNED")
        void lectureRoundOnNonStudyTypeThrows() {
            Announcement announcement = studyAnnouncement(study);
            when(announcementRepository.findById(100L)).thenReturn(Optional.of(announcement));

            assertThatThrownBy(() -> adminAnnounceService.updateAnnouncement(
                            100L, updateRequest(AnnouncementType.GENERAL, null, 1, null)))
                    .isInstanceOf(GeneralException.class)
                    .extracting(e -> ((GeneralException) e).getCode())
                    .isEqualTo(ErrorStatus.STUDY_NOT_ASSIGNED);
        }
    }

    @Nested
    @DisplayName("deleteAnnouncement() — 회차 동반 삭제")
    class DeleteAnnouncement {

        @Test
        @DisplayName("⑤ 회차 공지를 지우면 회차도 함께 삭제된다")
        void deletingLectureAnnouncementDeletesLecture() {
            Lecture existing = lecture(study, 2);
            Announcement announcement = persistedAnnouncement(
                    Announcement.createLectureAnnouncement(
                            "2회차", null, null, null, "본문", true, semester, study, existing),
                    100L);
            when(announcementRepository.findById(100L)).thenReturn(Optional.of(announcement));
            when(imageRepository.findAllByAnnouncementId(100L)).thenReturn(List.of());

            adminAnnounceService.deleteAnnouncement(100L);

            verify(lectureCommandService).deleteLecture(existing);
            verify(attachmentRepository).deleteAllByAnnouncementId(100L);
            verify(announcementRepository).delete(announcement);
        }

        @Test
        @DisplayName("회차 없는 스터디 공지를 지우면 회차 삭제는 호출되지 않는다")
        void deletingPlainStudyAnnouncementSkipsLectureDeletion() {
            Announcement announcement = persistedAnnouncement(
                    Announcement.createStudyAnnouncement("공지", null, null, null, "본문", true, semester, study), 100L);
            when(announcementRepository.findById(100L)).thenReturn(Optional.of(announcement));
            when(imageRepository.findAllByAnnouncementId(100L)).thenReturn(List.of());

            adminAnnounceService.deleteAnnouncement(100L);

            verify(lectureCommandService, never()).deleteLecture(any());
            verify(announcementRepository).delete(announcement);
        }
    }
}
