package com.hiarc.hiarc.api;

import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.hiarc.hiarc.domain.common.status.ActiveStatus;
import com.hiarc.hiarc.domain.common.vo.time.DateRange;
import com.hiarc.hiarc.domain.member.dao.MemberRepository;
import com.hiarc.hiarc.domain.member.domain.Member;
import com.hiarc.hiarc.domain.rating.dao.RatingV2Repository;
import com.hiarc.hiarc.domain.rating.domain.RatingV2;
import com.hiarc.hiarc.domain.semester.dao.SemesterRepository;
import com.hiarc.hiarc.domain.semester.domain.Semester;
import com.hiarc.hiarc.domain.semester.domain.SemesterRecruitment;
import com.hiarc.hiarc.domain.semester.domain.SemesterType;
import com.hiarc.hiarc.domain.study.dao.StudyRepository;
import com.hiarc.hiarc.domain.study.domain.Study;
import com.hiarc.hiarc.domain.study.domain.StudyRecruitment;
import com.hiarc.hiarc.support.IntegrationTestSupport;
import com.hiarc.hiarc.support.fixture.MemberFixture;
import java.time.LocalDate;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

/**
 * 핵심 컨트롤러 API smoke 테스트 (full {@code @SpringBootTest} + MockMvc).
 *
 * <p>local 프로필이라 permitAll + method security 미적용이므로 인증 없이 GET 엔드포인트를 호출할 수 있고, memberId 가 필요한 경우
 * {@code .with(user("<memberId>"))} 로 SecurityContext 를 채운다. 외부 연동은 {@link IntegrationTestSupport} 에서 목킹된다.
 */
class ApiSmokeTest extends IntegrationTestSupport {

    @Autowired
    private SemesterRepository semesterRepository;

    @Autowired
    private MemberRepository memberRepository;

    @Autowired
    private StudyRepository studyRepository;

    @Autowired
    private RatingV2Repository ratingV2Repository;

    private Study seedStudy() {
        Semester semester = seedCurrentSemester();
        Member instructor = seedMember();
        Study study = Study.createStudy(
                "스모크 스터디",
                instructor,
                false,
                semester,
                new DateRange(LocalDate.now().minusDays(2), LocalDate.now().plusDays(30)),
                null,
                null,
                null,
                null,
                null,
                new StudyRecruitment(
                        "주의", LocalDate.now().minusDays(10), LocalDate.now().minusDays(3)),
                true);
        return studyRepository.save(study);
    }

    private Semester seedCurrentSemester() {
        Semester semester = Semester.createSemester(2026, SemesterType.FIRST);
        semester.update(2026, SemesterType.FIRST, ActiveStatus.IN_PROGRESS);
        semester.updateRecruitment(SemesterRecruitment.createEmptySemesterRecruitment());
        return semesterRepository.save(semester);
    }

    /**
     * 회원과 그 {@link RatingV2} 를 함께 심는다.
     *
     * <p>운영에서는 모든 회원이 레이팅 v2 를 갖는다 — 기존 회원은 V10 백필이, 신규 회원은
     * {@code MemberService.fetchOrCreateFromOidc} 가 만든다. 이 시드는 리포지토리에 직접 저장해 그 경로를 건너뛰므로
     * 여기서 같은 상태를 맞춰 준다. <b>단언은 하나도 바뀌지 않았다</b> — 응답 계약은 그대로다.
     */
    private Member seedMember() {
        Member member = memberRepository.save(MemberFixture.regularNamed("smoke"));
        ratingV2Repository.save(RatingV2.createFor(member));
        return member;
    }

    @Nested
    @DisplayName("공개 GET happy-path")
    class PublicHappyPath {

        @Test
        @DisplayName("GET /semesters")
        void getSemesters() throws Exception {
            mockMvc.perform(get("/semesters")).andExpect(status().isOk());
        }

        @Test
        @DisplayName("GET /semesters/now")
        void getCurrentSemester() throws Exception {
            seedCurrentSemester();

            mockMvc.perform(get("/semesters/now")).andExpect(status().isOk());
        }

        @Test
        @DisplayName("GET /rating/now")
        void getRatingNow() throws Exception {
            mockMvc.perform(get("/rating/now")).andExpect(status().isOk());
        }

        @Test
        @DisplayName("GET /rating (overview)")
        void getRatingOverview() throws Exception {
            seedCurrentSemester();

            mockMvc.perform(get("/rating")).andExpect(status().isOk());
        }

        @Test
        @DisplayName("GET /rating/1/ranking")
        void getDivisionRanking() throws Exception {
            seedCurrentSemester();

            mockMvc.perform(get("/rating/1/ranking")).andExpect(status().isOk());
        }

        @Test
        @DisplayName("GET /rating/streak/ranking")
        void getStreakRanking() throws Exception {
            seedCurrentSemester();

            mockMvc.perform(get("/rating/streak/ranking")).andExpect(status().isOk());
        }

        @Test
        @DisplayName("GET /studies")
        void getStudies() throws Exception {
            mockMvc.perform(get("/studies")).andExpect(status().isOk());
        }

        @Test
        @DisplayName("GET /studies/now")
        void getPublicStudies() throws Exception {
            seedCurrentSemester();

            mockMvc.perform(get("/studies/now")).andExpect(status().isOk());
        }

        @Test
        @DisplayName("GET /awards")
        void getAwards() throws Exception {
            mockMvc.perform(get("/awards")).andExpect(status().isOk());
        }

        @Test
        @DisplayName("GET /announcements")
        void getAnnouncements() throws Exception {
            mockMvc.perform(get("/announcements")).andExpect(status().isOk());
        }
    }

    @Nested
    @DisplayName("관리자·스케줄 GET (local 프로필: method security 미적용)")
    class AdminAndSchedule {

        @Test
        @DisplayName("GET /schedule/upcoming")
        void upcomingSchedule() throws Exception {
            mockMvc.perform(get("/schedule/upcoming")).andExpect(status().isOk());
        }

        @Test
        @DisplayName("GET /schedule/external")
        void externalSchedule() throws Exception {
            mockMvc.perform(get("/schedule/external")).andExpect(status().isOk());
        }

        @Test
        @DisplayName("GET /admin/studies")
        void adminStudies() throws Exception {
            mockMvc.perform(get("/admin/studies")).andExpect(status().isOk());
        }

        @Test
        @DisplayName("GET /admin/members")
        void adminMembers() throws Exception {
            mockMvc.perform(get("/admin/members")).andExpect(status().isOk());
        }

        @Test
        @DisplayName("GET /admin/rating/season")
        void adminRatingSeasons() throws Exception {
            mockMvc.perform(get("/admin/rating/season")).andExpect(status().isOk());
        }

        @Test
        @DisplayName("GET /admin/rating/event")
        void adminRatingEvents() throws Exception {
            mockMvc.perform(get("/admin/rating/event")).andExpect(status().isOk());
        }

        @Test
        @DisplayName("GET /admin/awards")
        void adminAwards() throws Exception {
            mockMvc.perform(get("/admin/awards")).andExpect(status().isOk());
        }

        @Test
        @DisplayName("GET /admin/announcements")
        void adminAnnouncements() throws Exception {
            mockMvc.perform(get("/admin/announcements")).andExpect(status().isOk());
        }

        @Test
        @DisplayName("GET /admin/members/admin (관리자 목록)")
        void adminList() throws Exception {
            seedCurrentSemester();

            mockMvc.perform(get("/admin/members/admin")).andExpect(status().isOk());
        }

        @Test
        @DisplayName("GET /admin/members/instructor (강사 목록)")
        void instructorList() throws Exception {
            seedCurrentSemester();

            mockMvc.perform(get("/admin/members/instructor")).andExpect(status().isOk());
        }

        @Test
        @DisplayName("GET /admin/recruitment/{semesterId}")
        void recruitmentDetail() throws Exception {
            Semester semester = seedCurrentSemester();

            mockMvc.perform(get("/admin/recruitment/" + semester.getId())).andExpect(status().isOk());
        }

        @Test
        @DisplayName("GET /admin/recruitment/{semesterId}/members")
        void recruitingMembers() throws Exception {
            Semester semester = seedCurrentSemester();

            mockMvc.perform(get("/admin/recruitment/" + semester.getId() + "/members"))
                    .andExpect(status().isOk());
        }
    }

    @Nested
    @DisplayName("스터디 시드 후 상세 GET")
    class SeededStudy {

        @Test
        @DisplayName("GET /studies/{id} 상세")
        void studyDetail() throws Exception {
            Study study = seedStudy();

            mockMvc.perform(get("/studies/" + study.getId())).andExpect(status().isOk());
        }

        @Test
        @DisplayName("GET /studies/{id}/lecture")
        void studyLectures() throws Exception {
            Study study = seedStudy();

            mockMvc.perform(get("/studies/" + study.getId() + "/lecture")).andExpect(status().isOk());
        }

        @Test
        @DisplayName("GET /admin/studies/{id} 정보")
        void adminStudyInfo() throws Exception {
            Study study = seedStudy();

            mockMvc.perform(get("/admin/studies/" + study.getId())).andExpect(status().isOk());
        }

        @Test
        @DisplayName("GET /studies/{id}/announcements")
        void studyAnnouncements() throws Exception {
            Study study = seedStudy();

            mockMvc.perform(get("/studies/" + study.getId() + "/announcements")).andExpect(status().isOk());
        }

        @Test
        @DisplayName("GET /admin/studies/{id}/members")
        void adminStudyMembers() throws Exception {
            Study study = seedStudy();

            mockMvc.perform(get("/admin/studies/" + study.getId() + "/members")).andExpect(status().isOk());
        }

        @Test
        @DisplayName("GET /members/{memberId} (프로필 조회 happy-path)")
        void memberProfile() throws Exception {
            Member member = seedMember();

            mockMvc.perform(get("/members/" + member.getId())).andExpect(status().isOk());
        }

        @Test
        @DisplayName("GET /studies/{id}/announcements/{없는 id} → 404")
        void studyAnnouncementNotFound() throws Exception {
            Study study = seedStudy();

            mockMvc.perform(get("/studies/" + study.getId() + "/announcements/999999"))
                    .andExpect(status().isNotFound());
        }
    }

    @Nested
    @DisplayName("인증이 필요한 GET")
    class Authenticated {

        @Test
        @DisplayName("GET /studies/me")
        void getMyStudies() throws Exception {
            seedCurrentSemester();
            Member member = seedMember();

            mockMvc.perform(get("/studies/me")
                            .param("isCurrent", "true")
                            .with(user(member.getId().toString())))
                    .andExpect(status().isOk());
        }

        @Test
        @DisplayName("GET /members/me (내 프로필)")
        void myProfile() throws Exception {
            Member member = seedMember();

            mockMvc.perform(get("/members/me").with(user(member.getId().toString())))
                    .andExpect(status().isOk());
        }

        @Test
        @DisplayName("GET /members/my-signup-info")
        void mySignupInfo() throws Exception {
            Member member = seedMember();

            mockMvc.perform(get("/members/my-signup-info")
                            .with(user(member.getId().toString())))
                    .andExpect(status().isOk());
        }

        @Test
        @DisplayName("GET /awards/me (내 수상)")
        void myAwards() throws Exception {
            Member member = seedMember();

            mockMvc.perform(get("/awards/me").with(user(member.getId().toString())))
                    .andExpect(status().isOk());
        }

        @Test
        @DisplayName("GET /auth/me (내 정보)")
        void myAuthInfo() throws Exception {
            Member member = seedMember();

            mockMvc.perform(get("/auth/me").with(user(member.getId().toString())))
                    .andExpect(status().isOk());
        }
    }

    @Nested
    @DisplayName("대표 4xx")
    class ClientErrors {

        @Test
        @DisplayName("GET /studies/{없는 id} → 404 STUDY_NOT_FOUND")
        void studyNotFound() throws Exception {
            mockMvc.perform(get("/studies/999999")).andExpect(status().isNotFound());
        }

        @Test
        @DisplayName("GET /announcements/{없는 id} → 404")
        void announcementNotFound() throws Exception {
            mockMvc.perform(get("/announcements/999999")).andExpect(status().isNotFound());
        }

        @Test
        @DisplayName("GET /semesters/now → 현재 학기 없으면 404")
        void currentSemesterNotFound() throws Exception {
            mockMvc.perform(get("/semesters/now")).andExpect(status().isNotFound());
        }

        @Test
        @DisplayName("GET /members/search → 없는 handle이면 404 MEMBER_NOT_FOUND")
        void memberSearchNotFound() throws Exception {
            mockMvc.perform(get("/members/search").param("linearSolveHandle", "nonexistent"))
                    .andExpect(status().isNotFound());
        }

        @Test
        @DisplayName("GET /recruitment/application → 모집중 학기 없으면 400")
        void recruitmentNotInProgress() throws Exception {
            Member member = seedMember();

            mockMvc.perform(get("/recruitment/application")
                            .with(user(member.getId().toString())))
                    .andExpect(status().isBadRequest());
        }
    }
}
