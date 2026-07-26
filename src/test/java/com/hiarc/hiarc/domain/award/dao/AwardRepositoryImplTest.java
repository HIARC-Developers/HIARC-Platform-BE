package com.hiarc.hiarc.domain.award.dao;

import static org.assertj.core.api.Assertions.assertThat;

import com.hiarc.hiarc.domain.award.domain.Award;
import com.hiarc.hiarc.domain.award.dto.request.AwardSearchRequest;
import com.hiarc.hiarc.domain.award.dto.response.AwardResponse;
import com.hiarc.hiarc.domain.member.domain.Member;
import com.hiarc.hiarc.domain.rating.domain.Tier;
import com.hiarc.hiarc.domain.semester.domain.Semester;
import com.hiarc.hiarc.domain.semester.domain.SemesterType;
import com.hiarc.hiarc.global.config.QueryDslConfig;
import com.hiarc.hiarc.support.EntityPersister;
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
 * {@link AwardRepositoryImpl#search} QueryDSL 통합 테스트.
 *
 * <p>동적 조건(주최명·대회명·공식여부 null 분기)과 학기 기간 필터를 H2 로 검증한다.
 */
@DataJpaTest
@Import({QueryDslConfig.class, TestAuditingConfig.class})
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
class AwardRepositoryImplTest {

    @Autowired
    private TestEntityManager em;

    @Autowired
    private AwardRepository awardRepository;

    private Member member;

    private static final AwardSearchRequest EMPTY = new AwardSearchRequest(null, null, null, null, null);

    private Award persistOfficial(String org, String name, LocalDate date) {
        if (member == null) {
            member = EntityPersister.member(em, "회원", Tier.UNRATED, 0);
        }
        return em.persistAndFlush(Award.createOfficialAward(org, name, "금상", date, member));
    }

    private Award persistPersonal(String org, String name, LocalDate date) {
        if (member == null) {
            member = EntityPersister.member(em, "회원", Tier.UNRATED, 0);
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
}
