package com.hiarc.hiarc.domain.announcement.api;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.hiarc.hiarc.domain.announcement.dao.AnnouncementRepository;
import com.hiarc.hiarc.domain.announcement.domain.Announcement;
import com.hiarc.hiarc.domain.common.status.ActiveStatus;
import com.hiarc.hiarc.domain.member.dao.MemberRepository;
import com.hiarc.hiarc.domain.member.domain.Member;
import com.hiarc.hiarc.domain.semester.dao.SemesterRepository;
import com.hiarc.hiarc.domain.semester.domain.Semester;
import com.hiarc.hiarc.domain.semester.domain.SemesterRecruitment;
import com.hiarc.hiarc.domain.semester.domain.SemesterType;
import com.hiarc.hiarc.domain.study.dao.StudyRepository;
import com.hiarc.hiarc.domain.study.domain.Study;
import com.hiarc.hiarc.support.IntegrationTestSupport;
import com.hiarc.hiarc.support.fixture.MemberFixture;
import java.time.OffsetDateTime;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.test.util.ReflectionTestUtils;

/**
 * 관리자 공지 상세 응답에 LinearSolve 동기화 상태가 <b>추가</b>됐는지 확인한다.
 *
 * <p>핵심은 "추가" 다 — 기존 필드가 그대로 있어야 프론트가 깨지지 않는다. 그래서 새 필드뿐 아니라 기존 필드 몇 개도 함께 단언한다.
 */
class AdminAnnouncementSyncStatusApiTest extends IntegrationTestSupport {

    @Autowired
    private AnnouncementRepository announcementRepository;

    @Autowired
    private StudyRepository studyRepository;

    @Autowired
    private MemberRepository memberRepository;

    @Autowired
    private SemesterRepository semesterRepository;

    private Member admin;
    private Semester semester;
    private Study study;

    @BeforeEach
    void setUp() {
        Semester created = Semester.createSemester(2026, SemesterType.FIRST);
        created.update(2026, SemesterType.FIRST, ActiveStatus.IN_PROGRESS);
        created.updateRecruitment(SemesterRecruitment.createEmptySemesterRecruitment());
        semester = semesterRepository.save(created);
        admin = memberRepository.save(MemberFixture.admin());
        study = studyRepository.save(
                Study.createStudy("대상 스터디", admin, false, semester, null, null, null, null, null, null, null, true));
    }

    private Announcement seedAnnouncement() {
        Announcement announcement =
                Announcement.createStudyAnnouncement("공지", "장소", null, null, "본문", true, semester, study);
        ReflectionTestUtils.setField(announcement, "createdBy", admin);
        return announcementRepository.save(announcement);
    }

    @Test
    @DisplayName("한 번도 동기화되지 않은 공지는 linearSolveSync.isSynced 가 false 다")
    void neverSyncedAnnouncement() throws Exception {
        Announcement announcement = seedAnnouncement();

        mockMvc.perform(get("/admin/announcements/" + announcement.getId()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.linearSolveSync.isSynced").value(false))
                .andExpect(jsonPath("$.linearSolveSync.noticeId").doesNotExist())
                .andExpect(jsonPath("$.linearSolveSync.syncFailedAt").doesNotExist())
                // 기존 필드는 그대로여야 한다
                .andExpect(jsonPath("$.announcementId").value(announcement.getId()))
                .andExpect(jsonPath("$.title").value("공지"))
                .andExpect(jsonPath("$.place").value("장소"))
                .andExpect(jsonPath("$.isPublic").value(true));
    }

    @Test
    @DisplayName("동기화된 공지는 notice id 와 성공 시각이 드러난다")
    void syncedAnnouncement() throws Exception {
        Announcement announcement = seedAnnouncement();
        announcement.markSyncedToLinearSolve("ls-notice-1", OffsetDateTime.now());
        announcementRepository.save(announcement);

        mockMvc.perform(get("/admin/announcements/" + announcement.getId()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.linearSolveSync.isSynced").value(true))
                .andExpect(jsonPath("$.linearSolveSync.noticeId").value("ls-notice-1"))
                .andExpect(jsonPath("$.linearSolveSync.syncedAt").exists());
    }

    @Test
    @DisplayName("실패한 공지는 실패 시각과 사유가 드러난다 — 이게 운영자가 가진 유일한 창이다")
    void failedAnnouncement() throws Exception {
        Announcement announcement = seedAnnouncement();
        announcement.markLinearSolveSyncFailed(OffsetDateTime.now(), "LINEARSOLVE_RATE_LIMITED");
        announcementRepository.save(announcement);

        mockMvc.perform(get("/admin/announcements/" + announcement.getId()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.linearSolveSync.isSynced").value(false))
                .andExpect(jsonPath("$.linearSolveSync.syncFailedAt").exists())
                .andExpect(jsonPath("$.linearSolveSync.syncError").value("LINEARSOLVE_RATE_LIMITED"));
    }

    @Test
    @DisplayName("author_fallback 은 성공인 채로 사유만 드러난다 — syncFailedAt 이 비어 있어 실패와 구분된다")
    void authorFallbackIsNotAFailure() throws Exception {
        Announcement announcement = seedAnnouncement();
        announcement.markSyncedToLinearSolve("ls-notice-1", OffsetDateTime.now());
        announcement.noteLinearSolveSyncWarning("author_fallback: 팀 밖 계정");
        announcementRepository.save(announcement);

        mockMvc.perform(get("/admin/announcements/" + announcement.getId()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.linearSolveSync.isSynced").value(true))
                .andExpect(jsonPath("$.linearSolveSync.syncFailedAt").doesNotExist())
                .andExpect(jsonPath("$.linearSolveSync.syncError").value("author_fallback: 팀 밖 계정"));
    }
}
