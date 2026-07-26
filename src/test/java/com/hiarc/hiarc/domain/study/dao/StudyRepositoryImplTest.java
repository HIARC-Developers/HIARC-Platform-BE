package com.hiarc.hiarc.domain.study.dao;

import static org.assertj.core.api.Assertions.assertThat;

import com.hiarc.hiarc.domain.common.role.AdminRole;
import com.hiarc.hiarc.domain.common.role.MemberRole;
import com.hiarc.hiarc.domain.common.vo.time.DateRange;
import com.hiarc.hiarc.domain.member.domain.Member;
import com.hiarc.hiarc.domain.rating.domain.Rating;
import com.hiarc.hiarc.domain.semester.domain.Semester;
import com.hiarc.hiarc.domain.semester.domain.SemesterType;
import com.hiarc.hiarc.domain.study.domain.Study;
import com.hiarc.hiarc.domain.study.domain.StudyRecruitment;
import com.hiarc.hiarc.domain.study.dto.response.AllStudyResponse;
import com.hiarc.hiarc.global.config.QueryDslConfig;
import java.time.LocalDate;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.jdbc.AutoConfigureTestDatabase;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import org.springframework.boot.test.autoconfigure.orm.jpa.TestEntityManager;
import org.springframework.context.annotation.Import;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;

/**
 * {@link StudyRepositoryImpl} QueryDSL 통합 테스트.
 *
 * <p>동적 조건(semesterId·studyName null 분기)과 isPublic 필터, 페이지네이션을 H2 로 검증한다.
 */
@DataJpaTest
@Import(QueryDslConfig.class)
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
class StudyRepositoryImplTest {

    @Autowired
    private TestEntityManager em;

    @Autowired
    private StudyRepository studyRepository;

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

    private Semester persistSemester(int year) {
        return em.persistAndFlush(Semester.createSemester(year, SemesterType.FIRST));
    }

    private Study persistStudy(String name, Semester semester, boolean isPublic) {
        Study study = Study.builder()
                .name(name)
                .instructor(persistInstructor(name + "_강사"))
                .semester(semester)
                .isGroupStudy(false)
                .isPublic(isPublic)
                .dateRange(new DateRange(
                        LocalDate.now().minusDays(2), LocalDate.now().plusDays(30)))
                .recruitment(new StudyRecruitment(
                        "주의", LocalDate.now().minusDays(10), LocalDate.now().minusDays(3)))
                .build();
        return em.persistAndFlush(study);
    }

    @Nested
    @DisplayName("findAllWithInstructor(semesterId, studyName, pageable)")
    class WithNameFilter {

        @Test
        @DisplayName("semesterId 지정 시 해당 학기의 공개 스터디만 조회한다")
        void filtersBySemester() {
            Semester s1 = persistSemester(2025);
            Semester s2 = persistSemester(2026);
            persistStudy("Alpha", s1, true);
            persistStudy("Beta", s1, true);
            persistStudy("Gamma", s2, true);
            em.clear();

            Page<AllStudyResponse> page =
                    studyRepository.findAllWithInstructor(s1.getId(), null, PageRequest.of(0, 10));

            assertThat(page.getTotalElements()).isEqualTo(2);
        }

        @Test
        @DisplayName("semesterId가 null이면 모든 학기의 공개 스터디를 조회한다")
        void semesterIdNull_returnsAll() {
            Semester s1 = persistSemester(2025);
            Semester s2 = persistSemester(2026);
            persistStudy("Alpha", s1, true);
            persistStudy("Gamma", s2, true);
            em.clear();

            Page<AllStudyResponse> page = studyRepository.findAllWithInstructor(null, null, PageRequest.of(0, 10));

            assertThat(page.getTotalElements()).isEqualTo(2);
        }

        @Test
        @DisplayName("studyName이 주어지면 이름 부분 일치로 필터링한다")
        void filtersByName() {
            Semester s1 = persistSemester(2025);
            persistStudy("Alpha", s1, true);
            persistStudy("Beta", s1, true);
            em.clear();

            Page<AllStudyResponse> page =
                    studyRepository.findAllWithInstructor(s1.getId(), "alph", PageRequest.of(0, 10));

            assertThat(page.getContent())
                    .extracting(AllStudyResponse::studyName)
                    .containsExactly("Alpha");
        }

        @Test
        @DisplayName("비공개 스터디는 제외한다")
        void excludesPrivate() {
            Semester s1 = persistSemester(2025);
            persistStudy("Public", s1, true);
            persistStudy("Private", s1, false);
            em.clear();

            Page<AllStudyResponse> page =
                    studyRepository.findAllWithInstructor(s1.getId(), null, PageRequest.of(0, 10));

            assertThat(page.getTotalElements()).isEqualTo(1);
            assertThat(page.getContent().get(0).studyName()).isEqualTo("Public");
        }

        @Test
        @DisplayName("페이지 크기만큼 잘라 반환하되 total은 전체 개수다")
        void paginates() {
            Semester s1 = persistSemester(2025);
            persistStudy("A", s1, true);
            persistStudy("B", s1, true);
            persistStudy("C", s1, true);
            em.clear();

            Page<AllStudyResponse> page = studyRepository.findAllWithInstructor(s1.getId(), null, PageRequest.of(0, 2));

            assertThat(page.getContent()).hasSize(2);
            assertThat(page.getTotalElements()).isEqualTo(3);
        }
    }

    @Nested
    @DisplayName("findAllWithInstructor(semesterId, pageable)")
    class WithoutNameFilter {

        @Test
        @DisplayName("비공개 여부와 무관하게 해당 학기의 스터디를 모두 조회한다")
        void includesPrivate() {
            Semester s1 = persistSemester(2025);
            persistStudy("Public", s1, true);
            persistStudy("Private", s1, false);
            em.clear();

            Page<AllStudyResponse> page = studyRepository.findAllWithInstructor(s1.getId(), PageRequest.of(0, 10));

            assertThat(page.getTotalElements()).isEqualTo(2);
        }
    }
}
