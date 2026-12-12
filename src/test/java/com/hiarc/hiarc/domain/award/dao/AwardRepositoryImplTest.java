package com.hiarc.hiarc.domain.award.dao;

import static org.assertj.core.api.Assertions.assertThat;

import com.hiarc.hiarc.domain.award.domain.Award;
import com.hiarc.hiarc.domain.award.dto.request.AwardSearchRequest;
import com.hiarc.hiarc.domain.award.dto.response.AwardResponse;
import com.hiarc.hiarc.domain.member.domain.LegacyMember;
import com.hiarc.hiarc.domain.member.domain.MemberV3;
import com.hiarc.hiarc.domain.semester.domain.Semester;
import com.hiarc.hiarc.domain.semester.domain.SemesterType;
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
 * {@link AwardRepositoryImpl#search} QueryDSL 통합 테스트.
 *
 * <p>동적 조건(주최명·대회명·공식여부 null 분기)과 학기 기간 필터를 H2 로 검증한다. 전환 전 수상(구 회원만 있는 행)이 목록과 핸들 검색에 남는지도
 * 본다.
 */
@DataJpaTest
@Import({QueryDslConfig.class, TestAuditingConfig.class})
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
class AwardRepositoryImplTest {

    @Autowired
    private TestEntityManager em;

    @Autowired
    private AwardRepository awardRepository;

    private MemberV3 member;

    private static final AwardSearchRequest EMPTY = new AwardSearchRequest(null, null, null, null, null);

    private Award persistOfficial(String org, String name, LocalDate date) {
        if (member == null) {
            member = em.persistAndFlush(MemberFixture.regularNamed("회원"));
        }
        return em.persistAndFlush(Award.createOfficialAward(org, name, "금상", date, member));
    }

    private Award persistPersonal(String org, String name, LocalDate date) {
        if (member == null) {
            member = em.persistAndFlush(MemberFixture.regularNamed("회원"));
        }
        return em.persistAndFlush(Award.createPersonalAward(org, name, "참가", date, member));
    }

    @Test
    @DisplayName("주최명 조건으로 부분 일치 필터링한다")
    void filtersByOrganization() {
        persistOfficial("한국정보올림피아드", "KOI", LocalDate.of(2026, 5, 1));
        persistOfficial("ACM", "ICPC", LocalDate.of(2026, 5, 1));
        em.clear();

        Page<AwardResponse> page = awardRepository.search(
                new AwardSearchRequest("정보올림피아드", null, null, null, null), PageRequest.of(0, 10), null);

        assertThat(page.getContent()).extracting(AwardResponse::organization).containsExactly("한국정보올림피아드");
    }

    @Test
    @DisplayName("대회명 조건으로 부분 일치 필터링한다")
    void filtersByAwardName() {
        persistOfficial("주최", "ICPC 예선", LocalDate.of(2026, 5, 1));
        persistOfficial("주최", "KOI", LocalDate.of(2026, 5, 1));
        em.clear();

        Page<AwardResponse> page = awardRepository.search(
                new AwardSearchRequest(null, "ICPC", null, null, null), PageRequest.of(0, 10), null);

        assertThat(page.getContent()).extracting(AwardResponse::awardName).containsExactly("ICPC 예선");
    }

    @Test
    @DisplayName("공식 여부 조건으로 필터링한다")
    void filtersByIsOfficial() {
        persistOfficial("주최", "공식대회", LocalDate.of(2026, 5, 1));
        persistPersonal("주최", "개인대회", LocalDate.of(2026, 5, 1));
        em.clear();

        Page<AwardResponse> page = awardRepository.search(
                new AwardSearchRequest(null, null, null, true, null), PageRequest.of(0, 10), null);

        assertThat(page.getContent()).extracting(AwardResponse::awardName).containsExactly("공식대회");
    }

    @Test
    @DisplayName("학기가 주어지면 학기 기간 내 수상만 조회한다")
    void filtersBySemesterPeriod() {
        // 2026-1학기: 2026-03-01 ~ 2026-08-31
        Semester semester = Semester.createSemester(2026, SemesterType.FIRST);
        persistOfficial("주최", "학기내", LocalDate.of(2026, 5, 1));
        persistOfficial("주최", "학기밖", LocalDate.of(2026, 1, 1));
        em.clear();

        Page<AwardResponse> page = awardRepository.search(EMPTY, PageRequest.of(0, 10), semester);

        assertThat(page.getContent()).extracting(AwardResponse::awardName).containsExactly("학기내");
    }

    /** 전환 전 수상: 구 회원만 가리키는 수상 행. 아카이브 이름(studentName)은 만들 때 넣은 값이 남는다. */
    private void persistLegacyAward(String awardName, String legacyName) {
        LegacyMember legacy = em.persistAndFlush(LegacyFixture.member(legacyName));
        Award award = em.persistAndFlush(Award.createOfficialAward(
                "주최",
                awardName,
                "금상",
                LocalDate.of(2025, 5, 1),
                em.persistAndFlush(MemberFixture.regularNamed(legacyName))));
        EntityPersister.rewindToLegacy(em, "award", "award_id", award.getId(), "member_v3_id", "member_id", legacy);
    }

    @Test
    @DisplayName("전환 전 수상도 목록에 남고, 회원 번호는 null, 핸들은 구 핸들이다")
    void includesLegacyAward() {
        persistOfficial("주최", "새수상", LocalDate.of(2026, 5, 1));
        persistLegacyAward("지난수상", "선배");

        Page<AwardResponse> page = awardRepository.search(EMPTY, PageRequest.of(0, 10), null);

        assertThat(page.getTotalElements()).isEqualTo(2);
        AwardResponse legacy = page.getContent().stream()
                .filter(r -> r.awardName().equals("지난수상"))
                .findFirst()
                .orElseThrow();
        assertThat(legacy.memberId()).isNull();
        assertThat(legacy.memberName()).isEqualTo("선배");
        assertThat(legacy.handle()).isEqualTo("선배_handle");
    }

    @Test
    @DisplayName("이름·핸들 검색은 구 핸들로도 전환 전 수상을 찾는다")
    void searchesLegacyHandle() {
        persistOfficial("주최", "새수상", LocalDate.of(2026, 5, 1));
        persistLegacyAward("지난수상", "선배");

        Page<AwardResponse> page = awardRepository.search(
                new AwardSearchRequest(null, null, "선배_hand", null, null), PageRequest.of(0, 10), null);

        assertThat(page.getContent()).extracting(AwardResponse::awardName).containsExactly("지난수상");
        assertThat(page.getTotalElements()).isEqualTo(1);
    }
}
