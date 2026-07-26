package com.hiarc.hiarc.domain.study.dao;

import static org.assertj.core.api.Assertions.assertThat;

import com.hiarc.hiarc.domain.common.role.AdminRole;
import com.hiarc.hiarc.domain.common.role.MemberRole;
import com.hiarc.hiarc.domain.common.vo.time.DateRange;
import com.hiarc.hiarc.domain.member.domain.Member;
import com.hiarc.hiarc.domain.rating.domain.Rating;
import com.hiarc.hiarc.domain.semester.domain.Semester;
import com.hiarc.hiarc.domain.semester.domain.SemesterType;
import com.hiarc.hiarc.domain.study.domain.Student;
import com.hiarc.hiarc.domain.study.domain.Study;
import com.hiarc.hiarc.domain.study.domain.StudyRecruitment;
import com.hiarc.hiarc.global.config.QueryDslConfig;
import java.time.LocalDate;
import java.util.List;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.jdbc.AutoConfigureTestDatabase;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import org.springframework.boot.test.autoconfigure.orm.jpa.TestEntityManager;
import org.springframework.context.annotation.Import;

/**
 * {@link StudentRepositoryImpl} QueryDSL 통합 테스트.
 *
 * <p>{@code @DataJpaTest} + {@code @Import(QueryDslConfig.class)} (JPAQueryFactory 빈 포함). test yml 의 H2(MODE=PostgreSQL)를
 * 그대로 쓰기 위해 {@code @AutoConfigureTestDatabase(replace = NONE)}.
 */
@DataJpaTest
@Import(QueryDslConfig.class)
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
class StudentRepositoryImplTest {

    @Autowired
    private TestEntityManager em;

    @Autowired
    private StudentRepository studentRepository;

    private Member persistMember(String name) {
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

    private Study persistStudy(Member instructor) {
        Semester semester = em.persistAndFlush(Semester.createSemester(2026, SemesterType.FIRST));
        Study study = Study.builder()
                .name("스터디")
                .instructor(instructor)
                .semester(semester)
                .isGroupStudy(false)
                .isPublic(true)
                .dateRange(new DateRange(
                        LocalDate.now().minusDays(2), LocalDate.now().plusDays(30)))
                .recruitment(new StudyRecruitment(
                        "주의", LocalDate.now().minusDays(10), LocalDate.now().minusDays(3)))
                .build();
        return em.persistAndFlush(study);
    }

    private Student persistStudent(Member member, Study study) {
        return em.persistAndFlush(Student.createStudent(member, study));
    }

    @Test
    @DisplayName("해당 스터디의 학생들을 member fetch join으로 조회한다")
    void findStudyMembersWithDetails_returnsStudents() {
        Member instructor = persistMember("강사");
        Study study = persistStudy(instructor);
        persistStudent(persistMember("학생1"), study);
        persistStudent(persistMember("학생2"), study);
        em.clear();

        List<Student> result = studentRepository.findStudyMembersWithDetails(study.getId());

        assertThat(result).hasSize(2);
        // fetch join으로 member 가 로딩되어 접근 가능
        assertThat(result).allSatisfy(s -> assertThat(s.getMember().getName()).isNotBlank());
    }

    @Test
    @DisplayName("다른 스터디의 학생은 포함하지 않는다")
    void findStudyMembersWithDetails_excludesOtherStudy() {
        Member instructor = persistMember("강사");
        Study study = persistStudy(instructor);
        Study otherStudy = persistStudy(persistMember("강사2"));
        persistStudent(persistMember("학생1"), study);
        persistStudent(persistMember("타스터디학생"), otherStudy);
        em.clear();

        List<Student> result = studentRepository.findStudyMembersWithDetails(study.getId());

        assertThat(result).hasSize(1);
        assertThat(result.get(0).getMember().getName()).isEqualTo("학생1");
    }

    @Test
    @DisplayName("존재하지 않는 스터디면 빈 목록")
    void findStudyMembersWithDetails_empty() {
        assertThat(studentRepository.findStudyMembersWithDetails(999L)).isEmpty();
    }

    @Test
    @DisplayName("학생이 없는 스터디면 빈 목록")
    void findStudyMembersWithDetails_noStudents() {
        Study study = persistStudy(persistMember("강사"));
        em.clear();

        assertThat(studentRepository.findStudyMembersWithDetails(study.getId())).isEmpty();
    }
}
