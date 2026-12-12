package com.hiarc.hiarc.domain.study.dao;

import static org.assertj.core.api.Assertions.assertThat;

import com.hiarc.hiarc.domain.common.vo.time.DateRange;
import com.hiarc.hiarc.domain.member.domain.LegacyMember;
import com.hiarc.hiarc.domain.member.domain.MemberDisplay;
import com.hiarc.hiarc.domain.member.domain.MemberV3;
import com.hiarc.hiarc.domain.semester.domain.Semester;
import com.hiarc.hiarc.domain.semester.domain.SemesterType;
import com.hiarc.hiarc.domain.study.domain.Student;
import com.hiarc.hiarc.domain.study.domain.Study;
import com.hiarc.hiarc.domain.study.domain.StudyRecruitment;
import com.hiarc.hiarc.global.config.QueryDslConfig;
import com.hiarc.hiarc.support.EntityPersister;
import com.hiarc.hiarc.support.fixture.LegacyFixture;
import com.hiarc.hiarc.support.fixture.MemberFixture;
import java.time.LocalDate;
import java.util.List;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.boot.jdbc.test.autoconfigure.AutoConfigureTestDatabase;
import org.springframework.boot.jpa.test.autoconfigure.TestEntityManager;
import org.springframework.context.annotation.Import;

/**
 * {@link StudentRepositoryImpl} QueryDSL 통합 테스트.
 *
 * <p>{@code @DataJpaTest} + {@code @Import(QueryDslConfig.class)} (JPAQueryFactory 빈 포함). test yml 의 H2(MODE=PostgreSQL)를
 * 그대로 쓰기 위해 {@code @AutoConfigureTestDatabase(replace = NONE)}.
 *
 * <p>명단 쿼리 두 개({@code findStudyMembersWithDetails}, {@code findStudentsByStudyId})는 전환 전 수강생(구 회원만 있는 행)을 포함해야
 * 한다. inner join 이면 지난 스터디 명단이 비어 보인다.
 */
@DataJpaTest
@Import(QueryDslConfig.class)
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
class StudentRepositoryImplTest {

    @Autowired
    private TestEntityManager em;

    @Autowired
    private StudentRepository studentRepository;

    private MemberV3 persistMember(String name) {
        return em.persistAndFlush(MemberFixture.regularNamed(name));
    }

    private Study persistStudy(MemberV3 instructor) {
        Semester semester = em.persistAndFlush(Semester.createSemester(2026, SemesterType.FIRST));
        Study study = Study.createStudy(
                "스터디",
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
        return em.persistAndFlush(study);
    }

    private Student persistStudent(MemberV3 member, Study study) {
        return em.persistAndFlush(Student.createStudent(member, study));
    }

    /** 전환 전 수강생: 구 회원만 가리키는 수강 행. */
    private Student persistLegacyStudent(String name, Study study) {
        LegacyMember legacy = em.persistAndFlush(LegacyFixture.member(name));
        Student student = persistStudent(persistMember(name + "_임시"), study);
        EntityPersister.rewindToLegacy(
                em, "student", "study_member_id", student.getId(), "member_v3_id", "member_id", legacy);
        return student;
    }

    @Nested
    @DisplayName("전환 전 수강생이 섞인 명단")
    class MixedRoster {

        private Study study;

        void seed() {
            study = persistStudy(persistMember("강사"));
            persistStudent(persistMember("나학생"), study);
            persistLegacyStudent("가학생", study);
            persistStudent(persistMember("다학생"), study);
            em.clear();
        }

        private void assertMixedRoster(List<Student> roster) {
            assertThat(roster)
                    .extracting(s -> s.displayMember().name())
                    .as("두 회원 참조 중 있는 쪽 이름으로 정렬한다")
                    .containsExactly("가학생", "나학생", "다학생");
            MemberDisplay legacy = roster.get(0).displayMember();
            assertThat(legacy.memberId()).as("구 회원 번호는 내보내지 않는다").isNull();
            assertThat(legacy.handle()).isEqualTo("가학생_handle");
            assertThat(roster.get(1).displayMember().memberId()).isNotNull();
        }

        @Test
        @DisplayName("findStudyMembersWithDetails 는 구 회원만 있는 수강생도 포함한다")
        void detailsIncludesLegacy() {
            seed();

            assertMixedRoster(studentRepository.findStudyMembersWithDetails(study.getId()));
        }

        @Test
        @DisplayName("findStudentsByStudyId 는 구 회원만 있는 수강생도 포함한다")
        void rosterIncludesLegacy() {
            seed();

            assertMixedRoster(studentRepository.findStudentsByStudyId(study.getId()));
        }
    }

    @Test
    @DisplayName("해당 스터디의 학생들을 member fetch join으로 조회한다")
    void findStudyMembersWithDetails_returnsStudents() {
        MemberV3 instructor = persistMember("강사");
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
        MemberV3 instructor = persistMember("강사");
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
