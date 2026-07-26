package com.hiarc.hiarc.domain.semester.dao;

import static org.assertj.core.api.Assertions.assertThat;

import com.hiarc.hiarc.domain.common.role.AdminRole;
import com.hiarc.hiarc.domain.common.role.MemberRole;
import com.hiarc.hiarc.domain.member.domain.Member;
import com.hiarc.hiarc.domain.member.dto.request.MemberSearchRequest;
import com.hiarc.hiarc.domain.member.dto.response.MemberSearchResponse;
import com.hiarc.hiarc.domain.rating.domain.Rating;
import com.hiarc.hiarc.domain.semester.domain.Semester;
import com.hiarc.hiarc.domain.semester.domain.SemesterMember;
import com.hiarc.hiarc.domain.semester.domain.SemesterType;
import com.hiarc.hiarc.global.config.QueryDslConfig;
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
 * {@link SemesterMemberRepositoryImpl#search} QueryDSL 통합 테스트.
 *
 * <p>동적 조건(name·semesterId null 분기), APPROVED 필터, 페이지네이션을 H2 로 검증한다.
 */
@DataJpaTest
@Import(QueryDslConfig.class)
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
class SemesterMemberRepositoryImplTest {

    @Autowired
    private TestEntityManager em;

    @Autowired
    private SemesterMemberRepository semesterMemberRepository;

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

    private Semester persistSemester(int year) {
        return em.persistAndFlush(Semester.createSemester(year, SemesterType.FIRST));
    }

    private void persistApproved(Semester semester, Member member) {
        em.persistAndFlush(SemesterMember.createApprovedSemesterMember(semester, member));
    }

    private void persistPending(Semester semester, Member member) {
        em.persistAndFlush(SemesterMember.createPendingSemesterMember(semester, member));
    }

    private static final MemberSearchRequest EMPTY = new MemberSearchRequest(null, null, null, null);

    @Test
    @DisplayName("조건이 없으면 승인된 학회원을 모두 조회한다")
    void noFilter_returnsAllApproved() {
        Semester s = persistSemester(2026);
        persistApproved(s, persistMember("홍길동"));
        persistApproved(s, persistMember("김철수"));
        em.clear();

        Page<MemberSearchResponse> page = semesterMemberRepository.search(EMPTY, PageRequest.of(0, 10));

        assertThat(page.getTotalElements()).isEqualTo(2);
    }

    @Test
    @DisplayName("이름 조건이 주어지면 부분 일치로 필터링한다")
    void nameFilter() {
        Semester s = persistSemester(2026);
        persistApproved(s, persistMember("홍길동"));
        persistApproved(s, persistMember("김철수"));
        em.clear();

        Page<MemberSearchResponse> page =
                semesterMemberRepository.search(new MemberSearchRequest("홍", null, null, null), PageRequest.of(0, 10));

        assertThat(page.getContent()).extracting(MemberSearchResponse::name).containsExactly("홍길동");
    }

    @Test
    @DisplayName("semesterId 조건이 주어지면 해당 학기의 학회원만 조회한다")
    void semesterFilter() {
        Semester s1 = persistSemester(2025);
        Semester s2 = persistSemester(2026);
        persistApproved(s1, persistMember("홍길동"));
        persistApproved(s2, persistMember("김철수"));
        em.clear();

        Page<MemberSearchResponse> page = semesterMemberRepository.search(
                new MemberSearchRequest(null, null, s1.getId(), null), PageRequest.of(0, 10));

        assertThat(page.getTotalElements()).isEqualTo(1);
        assertThat(page.getContent().get(0).name()).isEqualTo("홍길동");
    }

    @Test
    @DisplayName("승인되지 않은(PENDING) 학회원은 제외한다")
    void onlyApproved() {
        Semester s = persistSemester(2026);
        persistApproved(s, persistMember("승인됨"));
        persistPending(s, persistMember("대기중"));
        em.clear();

        Page<MemberSearchResponse> page = semesterMemberRepository.search(EMPTY, PageRequest.of(0, 10));

        assertThat(page.getTotalElements()).isEqualTo(1);
        assertThat(page.getContent().get(0).name()).isEqualTo("승인됨");
    }

    @Test
    @DisplayName("페이지 크기만큼 잘라 반환하되 total은 전체 개수다")
    void paginates() {
        Semester s = persistSemester(2026);
        persistApproved(s, persistMember("A"));
        persistApproved(s, persistMember("B"));
        persistApproved(s, persistMember("C"));
        em.clear();

        Page<MemberSearchResponse> page = semesterMemberRepository.search(EMPTY, PageRequest.of(0, 2));

        assertThat(page.getContent()).hasSize(2);
        assertThat(page.getTotalElements()).isEqualTo(3);
    }
}
