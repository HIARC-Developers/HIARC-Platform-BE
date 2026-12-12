package com.hiarc.hiarc.domain.announcement.api;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.hiarc.hiarc.domain.announcement.dao.AnnouncementRepository;
import com.hiarc.hiarc.domain.announcement.domain.Announcement;
import com.hiarc.hiarc.domain.common.status.ActiveStatus;
import com.hiarc.hiarc.domain.member.dao.MemberV3Repository;
import com.hiarc.hiarc.domain.member.domain.MemberV3;
import com.hiarc.hiarc.domain.semester.dao.SemesterRepository;
import com.hiarc.hiarc.domain.semester.domain.Semester;
import com.hiarc.hiarc.domain.semester.domain.SemesterRecruitment;
import com.hiarc.hiarc.domain.semester.domain.SemesterType;
import com.hiarc.hiarc.domain.study.dao.StudyRepository;
import com.hiarc.hiarc.domain.study.domain.Study;
import com.hiarc.hiarc.support.IntegrationTestSupport;
import com.hiarc.hiarc.support.fixture.MemberFixture;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.test.util.ReflectionTestUtils;

/**
 * 관리자 공지 상세 응답의 계약을 지킨다.
 *
 * <p>#192 에서 LinearSolve 동기화 상태({@code linearSolveSync})만 응답에서 빠졌다. 나머지 필드가 그대로여야 프론트가 깨지지 않으므로 기존
 * 필드도 함께 단언한다.
 */
class AdminAnnouncementControllerTest extends IntegrationTestSupport {

    @Autowired
    private AnnouncementRepository announcementRepository;

    @Autowired
    private StudyRepository studyRepository;

    @Autowired
    private MemberV3Repository memberV3Repository;

    @Autowired
    private SemesterRepository semesterRepository;

    @Test
    @DisplayName("공지 상세는 기존 필드를 그대로 내려주고 linearSolveSync 는 내려주지 않는다")
    void detailKeepsFieldsWithoutLinearSolveSync() throws Exception {
        // given
        Semester created = Semester.createSemester(2026, SemesterType.FIRST);
        created.update(2026, SemesterType.FIRST, ActiveStatus.IN_PROGRESS);
        created.updateRecruitment(SemesterRecruitment.createEmptySemesterRecruitment());
        Semester semester = semesterRepository.save(created);
        MemberV3 admin = memberV3Repository.save(MemberFixture.admin());
        Study study = studyRepository.save(
                Study.createStudy("대상 스터디", admin, false, semester, null, null, null, null, null, null, null, true));
        Announcement announcement =
                Announcement.createStudyAnnouncement("공지", "장소", null, null, "본문", true, semester, study);
        ReflectionTestUtils.setField(announcement, "createdBy", admin);
        announcementRepository.save(announcement);

        // when & then
        mockMvc.perform(get("/admin/announcements/" + announcement.getId()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.announcementId").value(announcement.getId()))
                .andExpect(jsonPath("$.title").value("공지"))
                .andExpect(jsonPath("$.place").value("장소"))
                .andExpect(jsonPath("$.isPublic").value(true))
                .andExpect(jsonPath("$.studyId").value(study.getId()))
                .andExpect(jsonPath("$.linearSolveSync").doesNotExist());
    }
}
