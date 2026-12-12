package com.hiarc.hiarc.domain.rating.dao;

import static org.assertj.core.api.Assertions.assertThat;

import com.hiarc.hiarc.domain.member.domain.LegacyMember;
import com.hiarc.hiarc.domain.rating.domain.Division;
import com.hiarc.hiarc.domain.rating.domain.Event;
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
 * {@link EventScoreV2RepositoryCustomImpl} 이벤트 랭킹 QueryDSL 통합 테스트.
 *
 * <p>구 {@link EventScoreRepositoryCustomImplTest} 와 같은 시나리오를 v2 그래프로 다시 세운다.
 *
 * <p>{@link #divisionRankingOrdersBySeasonScore()} 가 이 클래스의 핵심이다 — 구현의 <b>정렬 키 비대칭</b>(이벤트 랭킹은
 * 이벤트 점수, 디비전 랭킹은 시즌 점수)을 두 정렬이 <b>어긋나는 데이터</b>로 못박는다. 정렬 키가 같은 데이터로는 이 성질이 드러나지 않는다.
 */
@DataJpaTest
@Import(QueryDslConfig.class)
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
class EventScoreV2RepositoryCustomImplTest {

    @Autowired
    private TestEntityManager em;

    @Autowired
    private EventScoreV2Repository eventScoreV2Repository;

    private LegacySemesterMember approvedWithRating(Semester semester, String name, Tier tier) {
        LegacyMember member = EntityPersister.member(em, name, tier, 0);
        EntityPersister.ratingV2(em, member, tier, 100);
        return EntityPersister.approvedSemesterMember(em, semester, member);
    }

    /** 시즌·이벤트 점수를 함께 가진 승인 학회원. */
    private void scored(
            Semester semester,
            Season season,
            Event event,
            String name,
            Division division,
            int seasonScore,
            int eventScore) {
        LegacySemesterMember sm = approvedWithRating(semester, name, divisionTier(division));
        EntityPersister.seasonScoreV2(em, season, sm, division, seasonScore);
        EntityPersister.eventScoreV2(em, event, sm, eventScore);
    }

    private static Tier divisionTier(Division division) {
        return switch (division) {
            case DIV_1 -> Tier.PLATINUM_5;
            case DIV_2 -> Tier.GOLD_5;
            case DIV_3 -> Tier.SILVER_5;
        };
    }

    @Test
    @DisplayName("이벤트 랭킹은 이벤트 점수 내림차순이다")
    void eventRankingOrdersByEventScore() {
        Semester semester = EntityPersister.semester(em, 2026);
        Season season = EntityPersister.season(em, semester);
        Event event = EntityPersister.event(em, season);
        scored(semester, season, event, "이벤트높음", Division.DIV_2, 10, 90);
        scored(semester, season, event, "이벤트낮음", Division.DIV_2, 99, 10);
        em.clear();

        List<RatingScoreRankingResponse> ranking = eventScoreV2Repository.findRankingByEvent(season, event);

        assertThat(ranking).extracting(RatingScoreRankingResponse::name).containsExactly("이벤트높음", "이벤트낮음");
    }

    @Test
    @DisplayName("디비전 랭킹은 시즌 점수 내림차순이다 — 구현의 비대칭을 그대로 유지한다")
    void divisionRankingOrdersBySeasonScore() {
        Semester semester = EntityPersister.semester(em, 2026);
        Season season = EntityPersister.season(em, semester);
        Event event = EntityPersister.event(em, season);
        // 두 정렬 키가 어긋나게 심는다 — 같은 방향이면 비대칭이 드러나지 않는다.
        scored(semester, season, event, "시즌높음", Division.DIV_2, 99, 10);
        scored(semester, season, event, "시즌낮음", Division.DIV_2, 10, 90);
        em.clear();

        List<RatingScoreRankingResponse> ranking =
                eventScoreV2Repository.findDivisionRankingBySeasonAndEvent(Division.DIV_2, season, event);

        assertThat(ranking)
                .as("이벤트 점수가 아니라 시즌 점수로 정렬한다(구 EventScoreRepositoryCustomImpl:147). 의도인지는 미확인이며 전환 범위 밖이다")
                .extracting(RatingScoreRankingResponse::name)
                .containsExactly("시즌높음", "시즌낮음");
    }

    @Test
    @DisplayName("디비전 조건이 주어지면 해당 디비전만 조회한다")
    void filtersByDivision() {
        Semester semester = EntityPersister.semester(em, 2026);
        Season season = EntityPersister.season(em, semester);
        Event event = EntityPersister.event(em, season);
        scored(semester, season, event, "골드", Division.DIV_2, 20, 20);
        scored(semester, season, event, "플래티넘", Division.DIV_1, 30, 30);
        em.clear();

        assertThat(eventScoreV2Repository.findDivisionRankingBySeasonAndEvent(Division.DIV_2, season, event))
                .extracting(RatingScoreRankingResponse::name)
                .containsExactly("골드");
    }

    @Test
    @DisplayName("시즌 점수가 없는 회원은 이벤트 랭킹에 나오지 않는다 — INNER 조인 동작 유지")
    void excludesMembersWithoutSeasonScore() {
        Semester semester = EntityPersister.semester(em, 2026);
        Season season = EntityPersister.season(em, semester);
        Event event = EntityPersister.event(em, season);
        LegacySemesterMember onlyEvent = approvedWithRating(semester, "이벤트만", Tier.GOLD_5);
        EntityPersister.eventScoreV2(em, event, onlyEvent, 50);
        em.clear();

        assertThat(eventScoreV2Repository.findRankingByEvent(season, event)).isEmpty();
    }

    @Test
    @DisplayName("승인되지 않은 학회원은 제외한다")
    void excludesNonApproved() {
        Semester semester = EntityPersister.semester(em, 2026);
        Season season = EntityPersister.season(em, semester);
        Event event = EntityPersister.event(em, season);
        LegacyMember member = EntityPersister.member(em, "미승인", Tier.GOLD_5, 0);
        EntityPersister.ratingV2(em, member, Tier.GOLD_5, 100);
        LegacySemesterMember pending = em.persistAndFlush(LegacyFixture.pendingSemesterMember(semester, member));
        EntityPersister.seasonScoreV2(em, season, pending, Division.DIV_2, 10);
        EntityPersister.eventScoreV2(em, event, pending, 10);
        em.clear();

        assertThat(eventScoreV2Repository.findRankingByEvent(season, event)).isEmpty();
    }

    @Test
    @DisplayName("다른 이벤트의 점수는 섞이지 않는다")
    void scopedToEvent() {
        Semester semester = EntityPersister.semester(em, 2026);
        Season season = EntityPersister.season(em, semester);
        Event target = EntityPersister.event(em, season);
        Event other = EntityPersister.event(em, season);
        LegacySemesterMember sm = approvedWithRating(semester, "회원", Tier.GOLD_5);
        EntityPersister.seasonScoreV2(em, season, sm, Division.DIV_2, 10);
        EntityPersister.eventScoreV2(em, other, sm, 50);
        em.clear();

        assertThat(eventScoreV2Repository.findRankingByEvent(season, target)).isEmpty();
    }

    @Test
    @DisplayName("이벤트 랭킹 페이지 조회는 이벤트 점수 정렬과 총건수를 유지한다")
    void paginatesEventRanking() {
        Semester semester = EntityPersister.semester(em, 2026);
        Season season = EntityPersister.season(em, semester);
        Event event = EntityPersister.event(em, season);
        for (int i = 0; i < 3; i++) {
            scored(semester, season, event, "회원" + i, Division.DIV_2, 10, i * 10);
        }
        em.clear();

        Page<RatingScoreRankingResponse> page =
                eventScoreV2Repository.findRankingByEvent(season, event, PageRequest.of(0, 2));

        assertThat(page.getTotalElements()).isEqualTo(3);
        assertThat(page.getContent())
                .extracting(RatingScoreRankingResponse::name)
                .containsExactly("회원2", "회원1");
    }

    @Test
    @DisplayName("디비전 랭킹 페이지 조회는 시즌 점수 정렬과 총건수를 유지한다")
    void paginatesDivisionRanking() {
        Semester semester = EntityPersister.semester(em, 2026);
        Season season = EntityPersister.season(em, semester);
        Event event = EntityPersister.event(em, season);
        for (int i = 0; i < 3; i++) {
            scored(semester, season, event, "회원" + i, Division.DIV_2, i * 10, 0);
        }
        em.clear();

        Page<RatingScoreRankingResponse> page = eventScoreV2Repository.findDivisionRankingBySeasonAndEvent(
                Division.DIV_2, season, event, PageRequest.of(0, 2));

        assertThat(page.getTotalElements()).isEqualTo(3);
        assertThat(page.getContent())
                .extracting(RatingScoreRankingResponse::name)
                .containsExactly("회원2", "회원1");
    }

    @Test
    @DisplayName("응답에 시즌 점수와 이벤트 점수가 함께 실린다")
    void projectsBothScores() {
        Semester semester = EntityPersister.semester(em, 2026);
        Season season = EntityPersister.season(em, semester);
        Event event = EntityPersister.event(em, season);
        scored(semester, season, event, "회원", Division.DIV_2, 33, 77);
        em.clear();

        RatingScoreRankingResponse response =
                eventScoreV2Repository.findRankingByEvent(season, event).getFirst();

        assertThat(response.currentSeasonScore()).isEqualTo(33);
        assertThat(response.currentEventScore()).isEqualTo(77);
        assertThat(response.tier()).isEqualTo(Tier.GOLD_5.getLevel());
    }
}
