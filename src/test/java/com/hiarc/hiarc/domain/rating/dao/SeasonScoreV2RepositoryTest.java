package com.hiarc.hiarc.domain.rating.dao;

import static org.assertj.core.api.Assertions.assertThat;

import com.hiarc.hiarc.domain.member.domain.LegacyMember;
import com.hiarc.hiarc.domain.rating.domain.Division;
import com.hiarc.hiarc.domain.rating.domain.Season;
import com.hiarc.hiarc.domain.rating.domain.SeasonScoreV2;
import com.hiarc.hiarc.domain.rating.domain.Tier;
import com.hiarc.hiarc.domain.semester.domain.LegacySemesterMember;
import com.hiarc.hiarc.domain.semester.domain.Semester;
import com.hiarc.hiarc.global.config.QueryDslConfig;
import com.hiarc.hiarc.support.EntityPersister;
import java.time.LocalDateTime;
import java.util.List;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.boot.jdbc.test.autoconfigure.AutoConfigureTestDatabase;
import org.springframework.boot.jpa.test.autoconfigure.TestEntityManager;
import org.springframework.context.annotation.Import;

/**
 * {@link SeasonScoreV2Repository} 조회 메서드 통합 테스트.
 *
 * <p>가장 중요한 케이스는 {@link #lifetimeQueryCrossesSemesters()} 다. v2 는 점수가 {@link LegacySemesterMember} 에 달려 학기마다
 * 행이 갈라지므로, 구 {@code findAllByRating} 의 cross-semester 시맨틱이 <b>실제로 보존되는지</b>를 데이터로 확인해야 한다.
 */
@DataJpaTest
@Import(QueryDslConfig.class)
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
class SeasonScoreV2RepositoryTest {

    @Autowired
    private TestEntityManager em;

    @Autowired
    private SeasonScoreV2Repository seasonScoreV2Repository;

    @Test
    @DisplayName("시즌과 학기 학회원으로 점수를 찾는다")
    void findsBySeasonAndSemesterMember() {
        Semester semester = EntityPersister.semester(em, 2026);
        LegacyMember member = EntityPersister.member(em, "회원", Tier.GOLD_5, 0);
        LegacySemesterMember semesterMember = EntityPersister.approvedSemesterMember(em, semester, member);
        Season season = EntityPersister.season(em, semester);
        EntityPersister.seasonScoreV2(em, season, semesterMember, Division.DIV_2, 70);
        em.clear();

        SeasonScoreV2 found = seasonScoreV2Repository
                .findBySeasonAndSemesterMember(season, semesterMember)
                .orElseThrow();

        assertThat(found.getScore()).isEqualTo(70);
        assertThat(found.getDivision()).isEqualTo(Division.DIV_2);
    }

    @Test
    @DisplayName("다른 학회원의 점수는 찾지 않는다")
    void doesNotLeakAcrossSemesterMembers() {
        Semester semester = EntityPersister.semester(em, 2026);
        LegacyMember scored = EntityPersister.member(em, "점수있음", Tier.GOLD_5, 0);
        LegacyMember unscored = EntityPersister.member(em, "점수없음", Tier.GOLD_5, 0);
        LegacySemesterMember scoredSm = EntityPersister.approvedSemesterMember(em, semester, scored);
        LegacySemesterMember unscoredSm = EntityPersister.approvedSemesterMember(em, semester, unscored);
        Season season = EntityPersister.season(em, semester);
        EntityPersister.seasonScoreV2(em, season, scoredSm, Division.DIV_2, 70);
        em.clear();

        assertThat(seasonScoreV2Repository.findBySeasonAndSemesterMember(season, unscoredSm))
                .isEmpty();
    }

    @Test
    @DisplayName("시즌·디비전으로 점수 내림차순 조회한다")
    void findsByDivisionOrderedByScoreDesc() {
        Semester semester = EntityPersister.semester(em, 2026);
        Season season = EntityPersister.season(em, semester);
        LegacySemesterMember low =
                EntityPersister.approvedSemesterMember(em, semester, EntityPersister.member(em, "낮음", Tier.GOLD_5, 0));
        LegacySemesterMember high =
                EntityPersister.approvedSemesterMember(em, semester, EntityPersister.member(em, "높음", Tier.GOLD_5, 0));
        LegacySemesterMember other = EntityPersister.approvedSemesterMember(
                em, semester, EntityPersister.member(em, "다른디비전", Tier.PLATINUM_5, 0));
        EntityPersister.seasonScoreV2(em, season, low, Division.DIV_2, 10);
        EntityPersister.seasonScoreV2(em, season, high, Division.DIV_2, 90);
        EntityPersister.seasonScoreV2(em, season, other, Division.DIV_1, 999);
        em.clear();

        List<SeasonScoreV2> ranking =
                seasonScoreV2Repository.findAllBySeasonAndDivisionOrderByScoreDesc(season, Division.DIV_2);

        assertThat(ranking).extracting(SeasonScoreV2::getScore).containsExactly(90, 10);
    }

    @Test
    @DisplayName("생애 기록은 학기를 가로질러 모으고 시즌 시작 내림차순으로 준다")
    void lifetimeQueryCrossesSemesters() {
        LegacyMember member = EntityPersister.member(em, "장수회원", Tier.GOLD_5, 0);

        Semester older = EntityPersister.semester(em, 2025);
        Semester newer = EntityPersister.semester(em, 2026);
        LegacySemesterMember olderSm = EntityPersister.approvedSemesterMember(em, older, member);
        LegacySemesterMember newerSm = EntityPersister.approvedSemesterMember(em, newer, member);

        // 시즌 시작 시각을 명시적으로 벌려 정렬을 결정적으로 만든다.
        Season olderSeason = em.persistAndFlush(Season.createSeason(
                "2025 시즌",
                LocalDateTime.now().minusDays(400),
                LocalDateTime.now().minusDays(300),
                older));
        Season newerSeason = em.persistAndFlush(Season.createSeason(
                "2026 시즌",
                LocalDateTime.now().minusDays(10),
                LocalDateTime.now().plusDays(20),
                newer));

        EntityPersister.seasonScoreV2(em, olderSeason, olderSm, Division.DIV_3, 11);
        EntityPersister.seasonScoreV2(em, newerSeason, newerSm, Division.DIV_2, 22);
        em.clear();

        List<SeasonScoreV2> lifetime = seasonScoreV2Repository.findAllByMember(member);

        assertThat(lifetime)
                .as("학기가 달라도 같은 회원의 기록이면 모두 나와야 한다 — 구 findAllByRating 의 시맨틱이다")
                .extracting(SeasonScoreV2::getScore)
                .containsExactly(22, 11);
    }

    @Test
    @DisplayName("다른 회원의 기록은 섞이지 않는다")
    void lifetimeQueryIsScopedToMember() {
        Semester semester = EntityPersister.semester(em, 2026);
        Season season = EntityPersister.season(em, semester);
        LegacyMember mine = EntityPersister.member(em, "나", Tier.GOLD_5, 0);
        LegacyMember theirs = EntityPersister.member(em, "남", Tier.GOLD_5, 0);
        EntityPersister.seasonScoreV2(
                em, season, EntityPersister.approvedSemesterMember(em, semester, mine), Division.DIV_2, 10);
        EntityPersister.seasonScoreV2(
                em, season, EntityPersister.approvedSemesterMember(em, semester, theirs), Division.DIV_2, 20);
        em.clear();

        assertThat(seasonScoreV2Repository.findAllByMember(mine))
                .extracting(SeasonScoreV2::getScore)
                .containsExactly(10);
    }
}
