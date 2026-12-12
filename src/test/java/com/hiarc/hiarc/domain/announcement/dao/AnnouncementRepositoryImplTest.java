package com.hiarc.hiarc.domain.announcement.dao;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.tuple;

import com.hiarc.hiarc.domain.announcement.domain.Announcement;
import com.hiarc.hiarc.domain.announcement.domain.AnnouncementType;
import com.hiarc.hiarc.domain.announcement.dto.request.AdminAnnouncementSearchRequest;
import com.hiarc.hiarc.domain.announcement.dto.response.AdminAnnouncementSimpleResponse;
import com.hiarc.hiarc.domain.announcement.dto.response.AnnouncementSimpleResponse;
import com.hiarc.hiarc.domain.common.vo.time.DateRange;
import com.hiarc.hiarc.domain.member.domain.LegacyMember;
import com.hiarc.hiarc.domain.member.domain.MemberV3;
import com.hiarc.hiarc.domain.semester.domain.Semester;
import com.hiarc.hiarc.domain.semester.domain.SemesterType;
import com.hiarc.hiarc.domain.study.domain.Study;
import com.hiarc.hiarc.domain.study.domain.StudyRecruitment;
import com.hiarc.hiarc.global.config.QueryDslConfig;
import com.hiarc.hiarc.support.EntityPersister;
import com.hiarc.hiarc.support.TestAuditingConfig;
import com.hiarc.hiarc.support.fixture.LegacyFixture;
import com.hiarc.hiarc.support.fixture.MemberFixture;
import java.time.LocalDate;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.boot.jdbc.test.autoconfigure.AutoConfigureTestDatabase;
import org.springframework.boot.jpa.test.autoconfigure.TestEntityManager;
import org.springframework.context.annotation.Import;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;

/**
 * {@link AnnouncementRepositoryImpl} QueryDSL 통합 테스트.
 *
 * <p>스터디 공지(회차 없음) 조회의 studyId·isPublic 필터를 H2 로 검증한다. 관리자 목록은 전환 전 작성자(구 감사 컬럼만 있는 행)도 빠뜨리지 않는지 본다.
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

    private MemberV3 persistInstructor(String name) {
        return em.persistAndFlush(MemberFixture.regularNamed(name));
    }

    private Study persistStudy(String name) {
        Study study = Study.createStudy(
                name,
                persistInstructor(name + "_강사"),
                false,
                semester(),
                new DateRange(LocalDate.now().minusDays(2), LocalDate.now().plusDays(30)),
                null,
                null,
                null,
                null,
                null,
                new StudyRecruitment(
                        "주의", LocalDate.now().minusDays(10), LocalDate.now().minusDays(3)),
                true);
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

    private Announcement persistGeneralAnnouncement(String title) {
        return em.persistAndFlush(Announcement.createCommonAnnouncement(
                title, null, null, null, "내용", AnnouncementType.GENERAL, null, null, null, true, semester()));
    }

    @Test
    @DisplayName("관리자 목록은 전환 전 작성자의 공지도 포함하고, 작성자 번호는 새 회원일 때만 채운다")
    void adminSearchIncludesLegacyAuthor() {
        MemberV3 author = em.persistAndFlush(MemberFixture.regularNamed("새운영진"));
        Announcement current = persistGeneralAnnouncement("새공지");
        // 테스트 감사자는 비어 있으므로 새 작성자도 SQL 로 넣는다.
        em.flush();
        em.getEntityManager()
                .createNativeQuery("UPDATE announcement SET created_member_v3_id = :author WHERE announcement_id = :id")
                .setParameter("author", author.getId())
                .setParameter("id", current.getId())
                .executeUpdate();
        Announcement old = persistGeneralAnnouncement("지난공지");
        LegacyMember legacy = em.persistAndFlush(LegacyFixture.member("구운영진"));
        EntityPersister.rewindToLegacy(
                em,
                "announcement",
                "announcement_id",
                old.getId(),
                "created_member_v3_id",
                "created_member_id",
                legacy);

        Page<AdminAnnouncementSimpleResponse> page = announcementRepository.search(
                new AdminAnnouncementSearchRequest(null, semester().getId(), null, null), PageRequest.of(0, 10));

        assertThat(page.getTotalElements()).isEqualTo(2);
        assertThat(page.getContent())
                .extracting(
                        AdminAnnouncementSimpleResponse::title,
                        AdminAnnouncementSimpleResponse::authorId,
                        AdminAnnouncementSimpleResponse::authorName)
                .containsExactlyInAnyOrder(tuple("새공지", author.getId(), "새운영진"), tuple("지난공지", null, "구운영진"));
    }
}
