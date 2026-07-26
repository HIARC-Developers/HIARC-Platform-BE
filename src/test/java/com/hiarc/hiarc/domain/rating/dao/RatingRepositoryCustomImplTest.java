package com.hiarc.hiarc.domain.rating.dao;

import static org.assertj.core.api.Assertions.assertThat;

import com.hiarc.hiarc.domain.member.domain.Member;
import com.hiarc.hiarc.domain.rating.domain.Division;
import com.hiarc.hiarc.domain.rating.domain.Tier;
import com.hiarc.hiarc.domain.rating.dto.response.RatingScoreRankingResponse;
import com.hiarc.hiarc.domain.semester.domain.Semester;
import com.hiarc.hiarc.global.config.QueryDslConfig;
import com.hiarc.hiarc.support.EntityPersister;
import java.util.List;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.jdbc.AutoConfigureTestDatabase;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import org.springframework.boot.test.autoconfigure.orm.jpa.TestEntityManager;
import org.springframework.context.annotation.Import;

/**
 * {@link RatingRepositoryCustomImpl} 디비전 랭킹 QueryDSL 통합 테스트.
 */
@DataJpaTest
@Import(QueryDslConfig.class)
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
class RatingRepositoryCustomImplTest {

    @Autowired
    private TestEntityManager em;

    @Autowired
    private RatingRepository ratingRepository;

    @Test
    @DisplayName("승인된 학회원을 총점 내림차순으로 조회한다")
    void ordersByTotalScoreDesc() {
        Semester semester = EntityPersister.semester(em, 2026);
        var low = EntityPersister.member(em, "낮은점수", Tier.GOLD_5, 50);
        var high = EntityPersister.member(em, "높은점수", Tier.GOLD_5, 100);
        EntityPersister.approvedSemesterMember(em, semester, low);
        EntityPersister.approvedSemesterMember(em, semester, high);
        em.clear();

        List<RatingScoreRankingResponse> ranking =
                ratingRepository.findDivisionRankingBySemester(Division.DIV_2, semester);

        assertThat(ranking).extracting(RatingScoreRankingResponse::name).containsExactly("높은점수", "낮은점수");
    }

    @Test
    @DisplayName("디비전 조건이 주어지면 해당 디비전만 조회한다")
    void filtersByDivision() {
        Semester semester = EntityPersister.semester(em, 2026);
        var div2 = EntityPersister.member(em, "골드", Tier.GOLD_5, 100); // DIV_2
        var div3 = EntityPersister.member(em, "실버", Tier.SILVER_5, 40); // DIV_3
        EntityPersister.approvedSemesterMember(em, semester, div2);
        EntityPersister.approvedSemesterMember(em, semester, div3);
        em.clear();

        List<RatingScoreRankingResponse> ranking =
                ratingRepository.findDivisionRankingBySemester(Division.DIV_2, semester);

        assertThat(ranking).extracting(RatingScoreRankingResponse::name).containsExactly("골드");
    }

    @Test
    @DisplayName("디비전이 null이면 전체 디비전을 조회한다")
    void divisionNull_returnsAll() {
        Semester semester = EntityPersister.semester(em, 2026);
        Member div2 = EntityPersister.member(em, "골드", Tier.GOLD_5, 100);
        Member div3 = EntityPersister.member(em, "실버", Tier.SILVER_5, 40);
        EntityPersister.approvedSemesterMember(em, semester, div2);
        EntityPersister.approvedSemesterMember(em, semester, div3);
        em.clear();

        List<RatingScoreRankingResponse> ranking = ratingRepository.findDivisionRankingBySemester(null, semester);

        assertThat(ranking).hasSize(2);
    }

    @Test
    @DisplayName("다른 학기의 학회원은 포함하지 않는다")
    void excludesOtherSemester() {
        Semester semester = EntityPersister.semester(em, 2026);
        Semester otherSemester = EntityPersister.semester(em, 2025);
        Member inSemester = EntityPersister.member(em, "현학기", Tier.GOLD_5, 100);
        Member other = EntityPersister.member(em, "타학기", Tier.GOLD_5, 100);
        EntityPersister.approvedSemesterMember(em, semester, inSemester);
        EntityPersister.approvedSemesterMember(em, otherSemester, other);
        em.clear();

        List<RatingScoreRankingResponse> ranking =
                ratingRepository.findDivisionRankingBySemester(Division.DIV_2, semester);

        assertThat(ranking).extracting(RatingScoreRankingResponse::name).containsExactly("현학기");
    }
}
