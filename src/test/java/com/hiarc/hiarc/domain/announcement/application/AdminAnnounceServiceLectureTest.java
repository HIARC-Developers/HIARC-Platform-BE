package com.hiarc.hiarc.domain.announcement.application;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.hiarc.hiarc.domain.announcement.dao.AnnouncementRepository;
import com.hiarc.hiarc.domain.announcement.domain.Announcement;
import com.hiarc.hiarc.domain.announcement.domain.AnnouncementType;
import com.hiarc.hiarc.domain.announcement.dto.request.AnnouncementCreateRequest;
import com.hiarc.hiarc.domain.announcement.dto.request.AnnouncementUpdateRequest;
import com.hiarc.hiarc.domain.announcement.dto.response.AdminAnnouncementSimpleResponse;
import com.hiarc.hiarc.domain.member.dao.MemberV3Repository;
import com.hiarc.hiarc.domain.member.domain.MemberV3;
import com.hiarc.hiarc.domain.semester.dao.SemesterRepository;
import com.hiarc.hiarc.domain.semester.domain.Semester;
import com.hiarc.hiarc.domain.study.dao.LectureRepository;
import com.hiarc.hiarc.domain.study.dao.StudentRepository;
import com.hiarc.hiarc.domain.study.dao.StudyRepository;
import com.hiarc.hiarc.domain.study.domain.Lecture;
import com.hiarc.hiarc.domain.study.domain.Student;
import com.hiarc.hiarc.domain.study.domain.Study;
import com.hiarc.hiarc.global.common.apiPayload.code.status.ErrorStatus;
import com.hiarc.hiarc.global.common.exception.GeneralException;
import com.hiarc.hiarc.support.IntegrationTestSupport;
import com.hiarc.hiarc.support.fixture.MemberFixture;
import com.hiarc.hiarc.support.fixture.SemesterFixture;
import jakarta.persistence.EntityManager;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;

/**
 * 회차(Lecture) 생명주기의 현재 동작을 고정한 특성화 테스트. 바람직한 동작이라는 뜻은 아님.
 * 회차를 저장하는 협력자가 바뀌어도 깨지지 않도록, 목 호출이 아닌 실 리포지토리의 영속 상태로 검증
 */
class AdminAnnounceServiceLectureTest extends IntegrationTestSupport {

    @Autowired
    private AdminAnnounceService adminAnnounceService;

    @Autowired
    private AnnouncementRepository announcementRepository;

    @Autowired
    private LectureRepository lectureRepository;

    @Autowired
    private StudyRepository studyRepository;

    @Autowired
    private StudentRepository studentRepository;

    @Autowired
    private MemberV3Repository memberV3Repository;

    @Autowired
    private SemesterRepository semesterRepository;

    @Autowired
    private EntityManager entityManager;

    private MemberV3 admin;
    private Semester semester;
    private Study study;

    @BeforeEach
    void setUp() {
        semester = semesterRepository.save(currentSemester());
        admin = memberV3Repository.save(MemberFixture.admin());
        study = seedStudy("대상 스터디");
        authenticateAs(admin);
    }

    @AfterEach
    void tearDown() {
        SecurityContextHolder.clearContext();
    }

    /** 공지를 비STUDY 로 바꾸는 수정은 공지 생성 시각으로 학기를 다시 찾으므로, 연도 고정 대신 오늘이 속한 학기 사용 */
    private Semester currentSemester() {
        return SemesterFixture.inProgressForToday();
    }

    private Study seedStudy(String name) {
        return studyRepository.save(
                Study.createStudy(name, admin, false, semester, null, null, null, null, null, null, null, true));
    }

    /** {@code MemberUtil.getCurrentMemberId()} 는 {@code Authentication.getName()} 을 memberId 로 해석 */
    private void authenticateAs(MemberV3 member) {
        SecurityContextHolder.getContext()
                .setAuthentication(
                        new UsernamePasswordAuthenticationToken(String.valueOf(member.getId()), null, List.of()));
    }

    /** 1차 캐시를 비워 다음 조회가 DB 상태를 읽게 함. 회차가 실제로 지워졌는지 확인할 때 필요 */
    private void flushAndClear() {
        entityManager.flush();
        entityManager.clear();
    }

    private AnnouncementCreateRequest createRequest(
            AnnouncementType type, Long studyId, Integer lectureRound, String title) {
        return new AnnouncementCreateRequest(
                title,
                "홍익대 T동",
                LocalDateTime.of(2026, 4, 1, 19, 0),
                LocalDateTime.of(2026, 4, 1, 21, 0),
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

    private Long createLectureAnnouncement(Study owner, int round, String title) {
        return adminAnnounceService
                .createAnnouncement(createRequest(AnnouncementType.STUDY, owner.getId(), round, title))
                .announcementId();
    }

    private Long createPlainStudyAnnouncement(Study owner, String title) {
        return adminAnnounceService
                .createAnnouncement(createRequest(AnnouncementType.STUDY, owner.getId(), null, title))
                .announcementId();
    }

    private Announcement reload(Long announcementId) {
        return announcementRepository.findById(announcementId).orElseThrow();
    }

    @Nested
    @DisplayName("createAnnouncement() — 회차 생성")
    class CreateAnnouncement {

        @Test
        @DisplayName("① STUDY 공지에 lectureRound 가 있으면 회차가 만들어져 공지에 연결된다")
        void createsLectureForStudyAnnouncementWithRound() {
            AdminAnnouncementSimpleResponse response = adminAnnounceService.createAnnouncement(
                    createRequest(AnnouncementType.STUDY, study.getId(), 3, "3주차 모임"));
            flushAndClear();

            assertThat(response.lectureRound()).isEqualTo(3);

            Lecture created = lectureRepository
                    .findByStudyAndRound(studyRepository.findById(study.getId()).orElseThrow(), 3)
                    .orElseThrow();
            assertThat(created.getTitle()).isEqualTo("3주차 모임");
            assertThat(created.getIsPublic()).isTrue();
            assertThat(created.getDateTimeRange().getStartDateTime()).isEqualTo(LocalDateTime.of(2026, 4, 1, 19, 0));
            assertThat(created.getDateTimeRange().getEndDateTime()).isEqualTo(LocalDateTime.of(2026, 4, 1, 21, 0));

            Announcement announcement = reload(response.announcementId());
            assertThat(announcement.isLectureAnnouncement()).isTrue();
            assertThat(announcement.getLecture().getId()).isEqualTo(created.getId());
            // 스터디 공지의 학기는 요청 시점 학기가 아니라 스터디 학기로 강제
            assertThat(announcement.getSemester().getId()).isEqualTo(semester.getId());
        }

        @Test
        @DisplayName("② 같은 스터디에 같은 회차가 이미 있으면 STUDY_LECTURE_ALREADY_EXISTS 이고 공지도 만들어지지 않는다")
        void duplicateRoundThrows() {
            createLectureAnnouncement(study, 3, "3주차 모임");
            flushAndClear();

            assertThatThrownBy(() -> adminAnnounceService.createAnnouncement(
                            createRequest(AnnouncementType.STUDY, study.getId(), 3, "3주차 재등록")))
                    .isInstanceOf(GeneralException.class)
                    .extracting(e -> ((GeneralException) e).getCode())
                    .isEqualTo(ErrorStatus.STUDY_LECTURE_ALREADY_EXISTS);

            assertThat(lectureRepository.findAllByStudy(
                            studyRepository.findById(study.getId()).orElseThrow()))
                    .hasSize(1);
        }

        @Test
        @DisplayName("lectureRound 가 없으면 회차를 만들지 않는다 (스터디 일반 공지)")
        void noRoundCreatesNoLecture() {
            Long announcementId = createPlainStudyAnnouncement(study, "공지");
            flushAndClear();

            Announcement announcement = reload(announcementId);
            assertThat(announcement.isStudyAnnouncement()).isTrue();
            assertThat(announcement.isLectureAnnouncement()).isFalse();
            assertThat(lectureRepository.findAllByStudy(
                            studyRepository.findById(study.getId()).orElseThrow()))
                    .isEmpty();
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

        /**
         * 회차만 지우고 {@code announcement.lecture_id} 는 끊지 않아 flush/commit 시점에 FK 위반 발생(운영에서는 500).
         * 같은 FK 가 운영 스키마(V1)에도 있어 H2 한정 현상이 아님. {@code updateLecture(null)} 로 고치면 동작 변경이라 별도 과제
         */
        @Test
        @DisplayName("③ 회차 공지 → 스터디 일반 공지: 회차 참조가 남아 flush 시 FK 위반 (현재 동작 고정)")
        void lectureToPlainStudyAnnouncementLeavesDanglingReference() {
            Long announcementId = createLectureAnnouncement(study, 2, "2주차");
            flushAndClear();

            adminAnnounceService.updateAnnouncement(
                    announcementId, updateRequest(AnnouncementType.STUDY, null, null, null));

            assertThat(reload(announcementId).getLecture()).isNotNull();
            assertThatThrownBy(AdminAnnounceServiceLectureTest.this::flushAndClear)
                    .rootCause()
                    .hasMessageContaining("Referential integrity constraint violation")
                    .hasMessageContaining("lecture_id");
        }

        @Test
        @DisplayName("④ 회차 번호 변경: 새 회차가 생기고 옛 회차는 사라지며 출석·과제 비트가 따라 옮겨진다")
        void roundChangeMovesWeeklyStatus() {
            Long announcementId = createLectureAnnouncement(study, 2, "2주차");
            Student student = studentRepository.save(Student.createStudent(admin, study));
            student.updateAttendanceStatus(2, true);
            student.updateAssignmentStatus(2, true);
            flushAndClear();

            adminAnnounceService.updateAnnouncement(
                    announcementId, updateRequest(AnnouncementType.STUDY, null, 5, null));
            flushAndClear();

            Study reloaded = studyRepository.findById(study.getId()).orElseThrow();
            assertThat(lectureRepository.findByStudyAndRound(reloaded, 2)).isEmpty();
            Lecture moved = lectureRepository.findByStudyAndRound(reloaded, 5).orElseThrow();
            assertThat(reload(announcementId).getLecture().getId()).isEqualTo(moved.getId());

            Student reloadedStudent =
                    studentRepository.findById(student.getId()).orElseThrow();
            assertThat(reloadedStudent.getAttendance().isActive(2)).isFalse();
            assertThat(reloadedStudent.getAssignment().isActive(2)).isFalse();
            assertThat(reloadedStudent.getAttendance().isActive(5)).isTrue();
            assertThat(reloadedStudent.getAssignment().isActive(5)).isTrue();
        }

        @Test
        @DisplayName("④-b 회차 번호를 이미 존재하는 회차로 바꾸면 STUDY_LECTURE_ALREADY_EXISTS")
        void roundChangeToExistingRoundThrows() {
            Long announcementId = createLectureAnnouncement(study, 2, "2주차");
            createLectureAnnouncement(study, 5, "5주차");
            flushAndClear();

            assertThatThrownBy(() -> adminAnnounceService.updateAnnouncement(
                            announcementId, updateRequest(AnnouncementType.STUDY, null, 5, null)))
                    .isInstanceOf(GeneralException.class)
                    .extracting(e -> ((GeneralException) e).getCode())
                    .isEqualTo(ErrorStatus.STUDY_LECTURE_ALREADY_EXISTS);
        }

        @Test
        @DisplayName("회차 번호가 그대로면 회차를 건드리지 않는다 — 공지 제목이 바뀌어도 회차 제목은 따라가지 않는다")
        void sameRoundKeepsLecture() {
            Long announcementId = createLectureAnnouncement(study, 2, "2주차");
            flushAndClear();
            Long lectureId = reload(announcementId).getLecture().getId();

            adminAnnounceService.updateAnnouncement(
                    announcementId, updateRequest(AnnouncementType.STUDY, null, 2, "제목 변경"));
            flushAndClear();

            Announcement announcement = reload(announcementId);
            assertThat(announcement.getTitle()).isEqualTo("제목 변경");
            assertThat(announcement.getLecture().getId()).isEqualTo(lectureId);
            assertThat(announcement.getLecture().getTitle()).isEqualTo("2주차");
        }

        @Test
        @DisplayName("스터디 일반 공지 → 회차 공지: 회차를 새로 만든다")
        void plainStudyAnnouncementToLectureCreatesLecture() {
            Long announcementId = createPlainStudyAnnouncement(study, "공지");
            flushAndClear();

            adminAnnounceService.updateAnnouncement(
                    announcementId, updateRequest(AnnouncementType.STUDY, null, 1, null));
            flushAndClear();

            Study reloaded = studyRepository.findById(study.getId()).orElseThrow();
            Lecture created = lectureRepository.findByStudyAndRound(reloaded, 1).orElseThrow();
            assertThat(reload(announcementId).getLecture().getId()).isEqualTo(created.getId());
        }

        @Test
        @DisplayName("⑤-b 스터디 일반 공지 → 이미 존재하는 회차로 변경하면 STUDY_LECTURE_ALREADY_EXISTS")
        void plainStudyAnnouncementToExistingRoundThrows() {
            createLectureAnnouncement(study, 1, "1주차");
            Long announcementId = createPlainStudyAnnouncement(study, "공지");
            flushAndClear();

            assertThatThrownBy(() -> adminAnnounceService.updateAnnouncement(
                            announcementId, updateRequest(AnnouncementType.STUDY, null, 1, null)))
                    .isInstanceOf(GeneralException.class)
                    .extracting(e -> ((GeneralException) e).getCode())
                    .isEqualTo(ErrorStatus.STUDY_LECTURE_ALREADY_EXISTS);
        }

        /** studyId 를 주지 않으면 requestStudy 가 기존 study 와 같아, ③ 과 같은 분기에서 같은 FK 위반 발생 */
        @Test
        @DisplayName("⑥ STUDY → 비STUDY 전환(스터디 참조 유지): ③ 과 같은 분기라 flush 시 FK 위반 (현재 동작 고정)")
        void studyToNonStudyKeepingSameStudyLeavesDanglingReference() {
            Long announcementId = createLectureAnnouncement(study, 2, "2주차");
            flushAndClear();

            adminAnnounceService.updateAnnouncement(
                    announcementId, updateRequest(AnnouncementType.GENERAL, null, null, null));

            Announcement announcement = reload(announcementId);
            assertThat(announcement.getAnnouncementType()).isEqualTo(AnnouncementType.GENERAL);
            assertThat(announcement.getStudy().getId()).isEqualTo(study.getId());
            assertThat(announcement.getLecture()).isNotNull();

            assertThatThrownBy(AdminAnnounceServiceLectureTest.this::flushAndClear)
                    .rootCause()
                    .hasMessageContaining("Referential integrity constraint violation")
                    .hasMessageContaining("lecture_id");
        }

        @Test
        @DisplayName("⑥-b STUDY → 비STUDY 전환(다른 studyId 지정): study 참조는 풀리지만 옛 회차는 삭제되지 않는다")
        void studyToNonStudyWithDifferentStudyClearsStudy() {
            Long announcementId = createLectureAnnouncement(study, 2, "2주차");
            Study other = seedStudy("다른 스터디");
            flushAndClear();

            adminAnnounceService.updateAnnouncement(
                    announcementId, updateRequest(AnnouncementType.GENERAL, other.getId(), null, null));
            flushAndClear();

            Announcement announcement = reload(announcementId);
            assertThat(announcement.getStudy()).isNull();
            assertThat(announcement.getAnnouncementType()).isEqualTo(AnnouncementType.GENERAL);

            // 현재 동작 고정. updateStudy(null) 이 isLectureAnnouncement() 검사보다 먼저라 회차 삭제 분기에 들어가지 못하고
            // 옛 회차가 고아로 남음. 수정은 후속 과제
            Study reloaded = studyRepository.findById(study.getId()).orElseThrow();
            assertThat(lectureRepository.findByStudyAndRound(reloaded, 2)).isPresent();
            assertThat(announcement.getLecture()).isNotNull();
        }

        @Test
        @DisplayName("⑦ 스터디 교체: 새 스터디에 회차를 새로 만든다 (옛 회차는 삭제되지 않고 고아로 남는다)")
        void studySwapRecreatesLecture() {
            Long announcementId = createLectureAnnouncement(study, 2, "2주차");
            Study other = seedStudy("다른 스터디");
            flushAndClear();

            adminAnnounceService.updateAnnouncement(
                    announcementId, updateRequest(AnnouncementType.STUDY, other.getId(), 4, null));
            flushAndClear();

            Study reloadedOther = studyRepository.findById(other.getId()).orElseThrow();
            Lecture created =
                    lectureRepository.findByStudyAndRound(reloadedOther, 4).orElseThrow();

            Announcement announcement = reload(announcementId);
            assertThat(announcement.getStudy().getId()).isEqualTo(other.getId());
            assertThat(announcement.getLecture().getId()).isEqualTo(created.getId());

            // 현재 동작 고정. ⑥-b 와 같은 원인으로 옛 회차 삭제 분기에 들어가지 못함
            Study reloaded = studyRepository.findById(study.getId()).orElseThrow();
            assertThat(lectureRepository.findByStudyAndRound(reloaded, 2)).isPresent();
        }

        @Test
        @DisplayName("⑦-b 스터디 교체 경로는 대상 스터디의 회차 중복을 검사하지 않아 같은 회차가 둘 생긴다")
        void studySwapDoesNotCheckDuplicateRound() {
            Long announcementId = createLectureAnnouncement(study, 2, "2주차");
            Study other = seedStudy("다른 스터디");
            adminAnnounceService.createAnnouncement(createRequest(AnnouncementType.STUDY, other.getId(), 4, "선점"));
            flushAndClear();

            adminAnnounceService.updateAnnouncement(
                    announcementId, updateRequest(AnnouncementType.STUDY, other.getId(), 4, null));
            flushAndClear();

            Study reloadedOther = studyRepository.findById(other.getId()).orElseThrow();
            assertThat(lectureRepository.findAllByStudy(reloadedOther).stream()
                            .filter(lecture -> lecture.getRound() == 4)
                            .toList())
                    .hasSize(2);
        }

        @Test
        @DisplayName("비스터디 공지 → 회차 공지로 전환할 수 있다")
        void nonStudyAnnouncementToLecture() {
            Long announcementId = adminAnnounceService
                    .createAnnouncement(createRequest(AnnouncementType.GENERAL, null, null, "일반 공지"))
                    .announcementId();
            flushAndClear();

            adminAnnounceService.updateAnnouncement(
                    announcementId, updateRequest(AnnouncementType.STUDY, study.getId(), 7, null));
            flushAndClear();

            Study reloaded = studyRepository.findById(study.getId()).orElseThrow();
            Lecture created = lectureRepository.findByStudyAndRound(reloaded, 7).orElseThrow();
            assertThat(reload(announcementId).getLecture().getId()).isEqualTo(created.getId());
        }

        @Test
        @DisplayName("lectureRound 가 있는데 타입이 STUDY 가 아니면 STUDY_NOT_ASSIGNED")
        void lectureRoundOnNonStudyTypeThrows() {
            Long announcementId = createPlainStudyAnnouncement(study, "공지");
            flushAndClear();

            assertThatThrownBy(() -> adminAnnounceService.updateAnnouncement(
                            announcementId, updateRequest(AnnouncementType.GENERAL, null, 1, null)))
                    .isInstanceOf(GeneralException.class)
                    .extracting(e -> ((GeneralException) e).getCode())
                    .isEqualTo(ErrorStatus.STUDY_NOT_ASSIGNED);
        }
    }

    @Nested
    @DisplayName("deleteAnnouncement() — 회차 동반 삭제")
    class DeleteAnnouncement {

        @Test
        @DisplayName("⑤ 회차 공지를 지우면 회차도 함께 삭제되고 학생 비트가 정리된다")
        void deletingLectureAnnouncementDeletesLecture() {
            Long announcementId = createLectureAnnouncement(study, 2, "2주차");
            Student student = studentRepository.save(Student.createStudent(admin, study));
            student.updateAttendanceStatus(2, true);
            student.updateAssignmentStatus(2, true);
            flushAndClear();

            adminAnnounceService.deleteAnnouncement(announcementId);
            flushAndClear();

            Study reloaded = studyRepository.findById(study.getId()).orElseThrow();
            assertThat(lectureRepository.findByStudyAndRound(reloaded, 2)).isEmpty();
            assertThat(announcementRepository.findById(announcementId)).isEmpty();

            Student reloadedStudent =
                    studentRepository.findById(student.getId()).orElseThrow();
            assertThat(reloadedStudent.getAttendance().isActive(2)).isFalse();
            assertThat(reloadedStudent.getAssignment().isActive(2)).isFalse();
        }

        @Test
        @DisplayName("회차 없는 스터디 공지를 지우면 회차는 그대로 남는다")
        void deletingPlainStudyAnnouncementSkipsLectureDeletion() {
            createLectureAnnouncement(study, 1, "1주차");
            Long plainId = createPlainStudyAnnouncement(study, "공지");
            flushAndClear();

            adminAnnounceService.deleteAnnouncement(plainId);
            flushAndClear();

            Study reloaded = studyRepository.findById(study.getId()).orElseThrow();
            assertThat(lectureRepository.findByStudyAndRound(reloaded, 1)).isPresent();
            assertThat(announcementRepository.findById(plainId)).isEmpty();
        }

        @Test
        @DisplayName("없는 공지를 지우면 ANNOUNCEMENT_NOT_FOUND")
        void deletingMissingAnnouncementThrows() {
            Optional<Announcement> none = announcementRepository.findById(-1L);
            assertThat(none).isEmpty();

            assertThatThrownBy(() -> adminAnnounceService.deleteAnnouncement(-1L))
                    .isInstanceOf(GeneralException.class)
                    .extracting(e -> ((GeneralException) e).getCode())
                    .isEqualTo(ErrorStatus.ANNOUNCEMENT_NOT_FOUND);
        }
    }
}
