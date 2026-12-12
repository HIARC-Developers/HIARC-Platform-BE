package com.hiarc.hiarc.domain.rating.dao;

import static org.assertj.core.api.Assertions.assertThat;

import com.hiarc.hiarc.domain.member.domain.LegacyMember;
import com.hiarc.hiarc.domain.rating.domain.Division;
import com.hiarc.hiarc.domain.rating.domain.Season;
import com.hiarc.hiarc.domain.rating.domain.Tier;
import com.hiarc.hiarc.domain.rating.dto.response.RatingScoreRankingResponse;
import com.hiarc.hiarc.domain.semester.domain.LegacySemesterMember;
import com.hiarc.hiarc.domain.semester.domain.Semester;
import com.hiarc.hiarc.global.config.QueryDslConfig;
import com.hiarc.hiarc.support.EntityPersister;
import com.hiarc.hiarc.support.fixture.LegacyFixture;
import java.util.List;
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
 * {@link SeasonScoreV2RepositoryCustomImpl} 시즌 디비전 랭킹 QueryDSL 통합 테스트.
 *
 * <p>구 {@link SeasonScoreRepositoryCustomImplTest} 와 <b>같은 시나리오</b>를 v2 그래프로 다시 세운다 — theta join 을
 * path join 으로 바꾼 것이 결과를 바꾸지 않았다는 증거가 되어야 한다.
 *
 * <p>{@link #excludesOtherSemesterMembers()} 는 구 테스트에 없던 케이스다. 구 쿼리의
 * {@code semesterMember.semester.eq(season.getSemester())} 조건을 v2 에서 뺐으므로, 그 조건 없이도 학기가 섞이지 않는지를
 * 데이터로 확인해야 한다.
 */
@DataJpaTest
@Import(QueryDslConfig.class)
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
class SeasonScoreV2RepositoryCustomImplTest {

    @Autowired
    private TestEntityManager em;

    @Autowired
    private SeasonScoreV2Repository seasonScoreV2Repository;

    /** 승인 학회원 + {@code RatingV2}(티어·총점) 를 함께 세운다. */
    private LegacySemesterMember approvedWithRating(Semester semester, String name, Tier tier, int totalScore) {
        LegacyMember member = EntityPersister.member(em, name, tier, 0);
        EntityPersister.ratingV2(em, member, tier, totalScore);
        return EntityPersister.approvedSemesterMember(em, semester, member);
    }

    @Test
    @DisplayName("시즌 점수 내림차순으로 조회한다")
    void ordersBySeasonScoreDesc() {
        Semester semester = EntityPersister.semester(em, 2026);
        Season season = EntityPersister.season(em, semester);
        LegacySemesterMember low = approvedWithRating(semester, "낮은시즌", Tier.GOLD_5, 100);
        LegacySemesterMember high = approvedWithRating(semester, "높은시즌", Tier.GOLD_5, 100);
        EntityPersister.seasonScoreV2(em, season, low, Division.DIV_2, 10);
        EntityPersister.seasonScoreV2(em, season, high, Division.DIV_2, 30);
        em.clear();

        List<RatingScoreRankingResponse> ranking =
                seasonScoreV2Repository.findDivisionRankingBySeason(Division.DIV_2, season);

        assertThat(ranking).extracting(RatingScoreRankingResponse::name).containsExactly("높은시즌", "낮은시즌");
    }

    @Test
    @DisplayName("디비전 조건이 주어지면 해당 디비전 시즌 점수만 조회한다")
    void filtersByDivision() {
        Semester semester = EntityPersister.semester(em, 2026);
        Season season = EntityPersister.season(em, semester);
        LegacySemesterMember div2 = approvedWithRating(semester, "골드", Tier.GOLD_5, 100);
        LegacySemesterMember div3 = approvedWithRating(semester, "실버", Tier.SILVER_5, 40);
        EntityPersister.seasonScoreV2(em, season, div2, Division.DIV_2, 20);
        EntityPersister.seasonScoreV2(em, season, div3, Division.DIV_3, 20);
        em.clear();

        List<RatingScoreRankingResponse> ranking =
                seasonScoreV2Repository.findDivisionRankingBySeason(Division.DIV_2, season);

        assertThat(ranking).extracting(RatingScoreRankingResponse::name).containsExactly("골드");
    }

    @Test
    @DisplayName("디비전이 null 이면 전 디비전을 조회한다")
    void noDivisionFilterReturnsAll() {
        Semester semester = EntityPersister.semester(em, 2026);
        Season season = EntityPersister.season(em, semester);
        LegacySemesterMember div2 = approvedWithRating(semester, "골드", Tier.GOLD_5, 100);
        LegacySemesterMember div3 = approvedWithRating(semester, "실버", Tier.SILVER_5, 40);
        EntityPersister.seasonScoreV2(em, season, div2, Division.DIV_2, 20);
        EntityPersister.seasonScoreV2(em, season, div3, Division.DIV_3, 30);
        em.clear();

        assertThat(seasonScoreV2Repository.findDivisionRankingBySeason(null, season))
                .extracting(RatingScoreRankingResponse::name)
                .containsExactly("실버", "골드");
    }

    @Test
    @DisplayName("시즌 점수가 없으면 빈 목록")
    void empty() {
        Semester semester = EntityPersister.semester(em, 2026);
        Season season = EntityPersister.season(em, semester);
        em.clear();

        assertThat(seasonScoreV2Repository.findDivisionRankingBySeason(Division.DIV_2, season))
                .isEmpty();
    }

    @Test
    @DisplayName("승인되지 않은 학회원의 시즌 점수는 제외한다")
    void excludesNonApproved() {
        Semester semester = EntityPersister.semester(em, 2026);
        Season season = EntityPersister.season(em, semester);
        LegacyMember member = EntityPersister.member(em, "미승인", Tier.GOLD_5, 0);
        EntityPersister.ratingV2(em, member, Tier.GOLD_5, 100);
        LegacySemesterMember pending = em.persistAndFlush(LegacyFixture.pendingSemesterMember(semester, member));
        EntityPersister.seasonScoreV2(em, season, pending, Division.DIV_2, 50);
        em.clear();

        assertThat(seasonScoreV2Repository.findDivisionRankingBySeason(Division.DIV_2, season))
                .isEmpty();
    }

    @Test
    @DisplayName("다른 학기 학회원의 점수는 섞이지 않는다 — 학기 조건을 뺀 근거를 데이터로 확인한다")
    void excludesOtherSemesterMembers() {
        Semester thisSemester = EntityPersister.semester(em, 2026);
        Semester lastSemester = EntityPersister.semester(em, 2025);
        Season season = EntityPersister.season(em, thisSemester);

        LegacySemesterMember current = approvedWithRating(thisSemester, "이번학기", Tier.GOLD_5, 100);
        // 같은 시즌에 지난 학기 학회원의 점수 행이 있더라도(정상 경로로는 생기지 않는다) 시즌 FK 로 이미 걸러진다.
        LegacySemesterMember past = approvedWithRating(lastSemester, "지난학기", Tier.GOLD_5, 100);
        EntityPersister.seasonScoreV2(em, season, current, Division.DIV_2, 10);
        em.clear();

        assertThat(seasonScoreV2Repository.findDivisionRankingBySeason(Division.DIV_2, season))
                .extracting(RatingScoreRankingResponse::name)
                .as("지난 학기 학회원 %s 는 이 시즌 점수 행이 없어 나오지 않는다", past.getName())
                .containsExactly("이번학기");
    }

    @Test
    @DisplayName("페이지 조회는 정렬·총건수를 유지한다")
    void paginates() {
        Semester semester = EntityPersister.semester(em, 2026);
        Season season = EntityPersister.season(em, semester);
        for (int i = 0; i < 3; i++) {
            LegacySemesterMember sm = approvedWithRating(semester, "회원" + i, Tier.GOLD_5, 100);
            EntityPersister.seasonScoreV2(em, season, sm, Division.DIV_2, i * 10);
        }
        em.clear();

        Page<RatingScoreRankingResponse> page =
                seasonScoreV2Repository.findDivisionRankingBySeason(Division.DIV_2, season, PageRequest.of(0, 2));

        assertThat(page.getTotalElements()).isEqualTo(3);
        assertThat(page.getContent())
                .extracting(RatingScoreRankingResponse::name)
                .containsExactly("회원2", "회원1");
    }

    @Test
    @DisplayName("응답에 RatingV2 의 티어·총점·일일점수가 실린다")
    void projectsRatingV2Fields() {
        Semester semester = EntityPersister.semester(em, 2026);
        Season season = EntityPersister.season(em, semester);
        LegacySemesterMember sm = approvedWithRating(semester, "회원", Tier.PLATINUM_5, 250);
        EntityPersister.seasonScoreV2(em, season, sm, Division.DIV_1, 77);
        em.clear();

        RatingScoreRankingResponse response = seasonScoreV2Repository
                .findDivisionRankingBySeason(Division.DIV_1, season)
                .getFirst();

        assertThat(response.tier())
                .as("응답의 tier 는 라벨이 아니라 level 이다 — 프론트 계약을 바꾸지 않는다")
                .isEqualTo(Tier.PLATINUM_5.getLevel());
        assertThat(response.totalScore()).isEqualTo(250);
        assertThat(response.currentSeasonScore()).isEqualTo(77);
    }
}
