package com.hiarc.hiarc.domain.rating.dao;

import static org.assertj.core.api.Assertions.assertThat;

import com.hiarc.hiarc.domain.member.domain.Member;
import com.hiarc.hiarc.domain.rating.domain.Division;
import com.hiarc.hiarc.domain.rating.domain.Event;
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
 * {@link EventScoreRepositoryCustomImpl} 이벤트 랭킹 QueryDSL 통합 테스트.
 *
 * <p>이벤트 랭킹 쿼리는 rating 에 대해 seasonScore·eventScore 를 모두 inner join 하므로 두 점수를 함께 영속화한다.
 */
@DataJpaTest
@Import(QueryDslConfig.class)
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
class EventScoreRepositoryCustomImplTest {

    @Autowired
    private TestEntityManager em;

    @Autowired
    private EventScoreRepository eventScoreRepository;

    /** rating 하나에 대해 semesterMember(APPROVED)·seasonScore·eventScore 를 모두 만든다. */
    private Member rankedMember(Semester semester, Season season, Event event, String name, int eventScore) {
        Member member = EntityPersister.member(em, name, Tier.GOLD_5, 100);
        EntityPersister.approvedSemesterMember(em, semester, member);
        EntityPersister.seasonScore(em, season, member, 10);
        EntityPersister.eventScore(em, event, member, eventScore);
        return member;
    }

    @Test
    @DisplayName("이벤트 점수 내림차순으로 조회한다")
    void ordersByEventScoreDesc() {
        Semester semester = EntityPersister.semester(em, 2026);
        Season season = EntityPersister.season(em, semester);
        Event event = EntityPersister.event(em, season);
        rankedMember(semester, season, event, "낮은이벤트", 5);
        rankedMember(semester, season, event, "높은이벤트", 40);
        em.clear();

        List<RatingScoreRankingResponse> ranking = eventScoreRepository.findRankingByEvent(season, event);

        assertThat(ranking).extracting(RatingScoreRankingResponse::name).containsExactly("높은이벤트", "낮은이벤트");
    }

    @Test
    @DisplayName("이벤트 랭킹은 이벤트 점수를 함께 담는다")
    void includesEventScore() {
        Semester semester = EntityPersister.semester(em, 2026);
        Season season = EntityPersister.season(em, semester);
        Event event = EntityPersister.event(em, season);
        rankedMember(semester, season, event, "참가자", 25);
        em.clear();

        List<RatingScoreRankingResponse> ranking = eventScoreRepository.findRankingByEvent(season, event);

        assertThat(ranking).singleElement().satisfies(r -> {
            assertThat(r.currentEventScore()).isEqualTo(25);
            assertThat(r.currentSeasonScore()).isEqualTo(10);
        });
    }

    @Test
    @DisplayName("디비전별 이벤트 랭킹은 해당 디비전만 조회한다")
    void divisionRanking() {
        Semester semester = EntityPersister.semester(em, 2026);
        Season season = EntityPersister.season(em, semester);
        Event event = EntityPersister.event(em, season);
        rankedMember(semester, season, event, "골드", 30);
        // DIV_3 참가자
        Member div3 = EntityPersister.member(em, "실버", Tier.SILVER_5, 40);
        EntityPersister.approvedSemesterMember(em, semester, div3);
        EntityPersister.seasonScore(em, season, div3, 10);
        EntityPersister.eventScore(em, event, div3, 30);
        em.clear();

        List<RatingScoreRankingResponse> ranking =
                eventScoreRepository.findDivisionRankingBySeasonAndEvent(Division.DIV_2, season, event);

        assertThat(ranking).extracting(RatingScoreRankingResponse::name).containsExactly("골드");
    }

    @Test
    @DisplayName("이벤트 점수가 없으면 빈 목록")
    void empty() {
        Semester semester = EntityPersister.semester(em, 2026);
        Season season = EntityPersister.season(em, semester);
        Event event = EntityPersister.event(em, season);
        em.clear();

        assertThat(eventScoreRepository.findRankingByEvent(season, event)).isEmpty();
    }
}
