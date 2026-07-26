package com.hiarc.hiarc.domain.rating.dao;

import static org.assertj.core.api.Assertions.assertThat;

import com.hiarc.hiarc.domain.member.domain.Member;
import com.hiarc.hiarc.domain.rating.domain.Division;
import com.hiarc.hiarc.domain.rating.domain.Season;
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
 * {@link SeasonScoreRepositoryCustomImpl} 시즌 디비전 랭킹 QueryDSL 통합 테스트.
 */
@DataJpaTest
@Import(QueryDslConfig.class)
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
class SeasonScoreRepositoryCustomImplTest {

    @Autowired
    private TestEntityManager em;

    @Autowired
    private SeasonScoreRepository seasonScoreRepository;

    @Test
    @DisplayName("시즌 점수 내림차순으로 조회한다")
    void ordersBySeasonScoreDesc() {
        Semester semester = EntityPersister.semester(em, 2026);
        Season season = EntityPersister.season(em, semester);
        Member low = EntityPersister.member(em, "낮은시즌", Tier.GOLD_5, 100);
        Member high = EntityPersister.member(em, "높은시즌", Tier.GOLD_5, 100);
        EntityPersister.approvedSemesterMember(em, semester, low);
        EntityPersister.approvedSemesterMember(em, semester, high);
        EntityPersister.seasonScore(em, season, low, 10);
        EntityPersister.seasonScore(em, season, high, 30);
        em.clear();

        List<RatingScoreRankingResponse> ranking =
                seasonScoreRepository.findDivisionRankingBySeason(Division.DIV_2, season);

        assertThat(ranking).extracting(RatingScoreRankingResponse::name).containsExactly("높은시즌", "낮은시즌");
    }

    @Test
    @DisplayName("디비전 조건이 주어지면 해당 디비전 시즌 점수만 조회한다")
    void filtersByDivision() {
        Semester semester = EntityPersister.semester(em, 2026);
        Season season = EntityPersister.season(em, semester);
        Member div2 = EntityPersister.member(em, "골드", Tier.GOLD_5, 100);
        Member div3 = EntityPersister.member(em, "실버", Tier.SILVER_5, 40);
        EntityPersister.approvedSemesterMember(em, semester, div2);
        EntityPersister.approvedSemesterMember(em, semester, div3);
        EntityPersister.seasonScore(em, season, div2, 20);
        EntityPersister.seasonScore(em, season, div3, 20);
        em.clear();

        List<RatingScoreRankingResponse> ranking =
                seasonScoreRepository.findDivisionRankingBySeason(Division.DIV_2, season);

        assertThat(ranking).extracting(RatingScoreRankingResponse::name).containsExactly("골드");
    }

    @Test
    @DisplayName("시즌 점수가 없으면 빈 목록")
    void empty() {
        Semester semester = EntityPersister.semester(em, 2026);
        Season season = EntityPersister.season(em, semester);
        em.clear();

        assertThat(seasonScoreRepository.findDivisionRankingBySeason(Division.DIV_2, season))
                .isEmpty();
    }

    @Test
    @DisplayName("승인되지 않은 회원의 시즌 점수는 제외한다")
    void excludesNonApproved() {
        Semester semester = EntityPersister.semester(em, 2026);
        Season season = EntityPersister.season(em, semester);
        Member notApproved = EntityPersister.member(em, "미승인", Tier.GOLD_5, 100);
        // approvedSemesterMember 를 만들지 않음 → 조인 조건(APPROVED) 불충족
        EntityPersister.seasonScore(em, season, notApproved, 50);
        em.clear();

        assertThat(seasonScoreRepository.findDivisionRankingBySeason(Division.DIV_2, season))
                .isEmpty();
    }
}
