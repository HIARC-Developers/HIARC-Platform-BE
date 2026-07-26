package com.hiarc.hiarc.domain.announcement.dao;

import static org.assertj.core.api.Assertions.assertThat;

import com.hiarc.hiarc.domain.announcement.domain.Announcement;
import com.hiarc.hiarc.domain.announcement.dto.response.AnnouncementSimpleResponse;
import com.hiarc.hiarc.domain.common.role.AdminRole;
import com.hiarc.hiarc.domain.common.role.MemberRole;
import com.hiarc.hiarc.domain.common.vo.time.DateRange;
import com.hiarc.hiarc.domain.member.domain.Member;
import com.hiarc.hiarc.domain.rating.domain.Rating;
import com.hiarc.hiarc.domain.semester.domain.Semester;
import com.hiarc.hiarc.domain.semester.domain.SemesterType;
import com.hiarc.hiarc.domain.study.domain.Study;
import com.hiarc.hiarc.domain.study.domain.StudyRecruitment;
import com.hiarc.hiarc.global.config.QueryDslConfig;
import com.hiarc.hiarc.support.TestAuditingConfig;
import java.time.LocalDate;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.jdbc.AutoConfigureTestDatabase;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import org.springframework.boot.test.autoconfigure.orm.jpa.TestEntityManager;
import org.springframework.context.annotation.Import;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;

/**
 * {@link AnnouncementRepositoryImpl#findStudyAnnouncements} QueryDSL 통합 테스트.
 *
 * <p>스터디 공지(회차 없음) 조회의 studyId·isPublic 필터를 H2 로 검증한다.
 */
@DataJpaTest
@Import({QueryDslConfig.class, TestAuditingConfig.class})
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
class AnnouncementRepositoryImplTest {

    @Autowired
    private TestEntityManager em;

    @Autowired
    private AnnouncementRepository announcementRepository;

    private Semester semester;

    private Semester semester() {
        if (semester == null) {
            semester = em.persistAndFlush(Semester.createSemester(2026, SemesterType.FIRST));
        }
        return semester;
    }

    private Member persistInstructor(String name) {
        Member member = Member.builder()
                .name(name)
                .bojHandle(name + "_handle")
                .email(name + "@hiarc.test")
                .memberRole(MemberRole.REGULAR)
                .adminRole(AdminRole.NONE)
                .isDoubleMajor(false)
                .rating(Rating.createEmptyRating())
                .build();
        return em.persistAndFlush(member);
    }

    private Study persistStudy(String name) {
        Study study = Study.builder()
                .name(name)
                .instructor(persistInstructor(name + "_강사"))
                .semester(semester())
                .isGroupStudy(false)
                .isPublic(true)
                .dateRange(new DateRange(
                        LocalDate.now().minusDays(2), LocalDate.now().plusDays(30)))
                .recruitment(new StudyRecruitment(
                        "주의", LocalDate.now().minusDays(10), LocalDate.now().minusDays(3)))
                .build();
        return em.persistAndFlush(study);
    }

    private void persistStudyAnnouncement(String title, Study study, boolean isPublic) {
        em.persistAndFlush(
                Announcement.createStudyAnnouncement(title, "장소", null, null, "내용", isPublic, semester(), study));
    }

    @Test
    @DisplayName("해당 스터디의 공지만 조회한다")
    void filtersByStudy() {
        Study study = persistStudy("스터디A");
        Study other = persistStudy("스터디B");
        persistStudyAnnouncement("A공지", study, true);
        persistStudyAnnouncement("B공지", other, true);
        em.clear();

        Page<AnnouncementSimpleResponse> page =
                announcementRepository.findStudyAnnouncements(study.getId(), null, PageRequest.of(0, 10));

        assertThat(page.getContent())
                .extracting(AnnouncementSimpleResponse::title)
                .containsExactly("A공지");
    }

    @Test
    @DisplayName("isPublic=true이면 공개 공지만 조회한다")
    void filtersByPublic() {
        Study study = persistStudy("스터디A");
        persistStudyAnnouncement("공개", study, true);
        persistStudyAnnouncement("비공개", study, false);
        em.clear();

        Page<AnnouncementSimpleResponse> page =
                announcementRepository.findStudyAnnouncements(study.getId(), true, PageRequest.of(0, 10));

        assertThat(page.getContent())
                .extracting(AnnouncementSimpleResponse::title)
                .containsExactly("공개");
    }

    @Test
    @DisplayName("isPublic이 null이면 공개/비공개 모두 조회한다")
    void isPublicNull_returnsAll() {
        Study study = persistStudy("스터디A");
        persistStudyAnnouncement("공개", study, true);
        persistStudyAnnouncement("비공개", study, false);
        em.clear();

        Page<AnnouncementSimpleResponse> page =
                announcementRepository.findStudyAnnouncements(study.getId(), null, PageRequest.of(0, 10));

        assertThat(page.getTotalElements()).isEqualTo(2);
    }

    @Test
    @DisplayName("공지가 없으면 빈 페이지")
    void empty() {
        Study study = persistStudy("스터디A");
        em.clear();

        assertThat(announcementRepository.findStudyAnnouncements(study.getId(), null, PageRequest.of(0, 10)))
                .isEmpty();
    }
}
