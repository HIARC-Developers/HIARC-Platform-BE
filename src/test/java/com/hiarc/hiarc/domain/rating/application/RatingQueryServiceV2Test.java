package com.hiarc.hiarc.domain.rating.application;

import static org.assertj.core.api.Assertions.assertThat;

import com.hiarc.hiarc.domain.member.domain.Member;
import com.hiarc.hiarc.domain.member.dto.MemberRatingDto;
import com.hiarc.hiarc.domain.member.dto.MemberRatingRecordDto;
import com.hiarc.hiarc.domain.rating.dao.EventScoreV2Repository;
import com.hiarc.hiarc.domain.rating.dao.SeasonScoreV2Repository;
import com.hiarc.hiarc.domain.rating.domain.Division;
import com.hiarc.hiarc.domain.rating.domain.Event;
import com.hiarc.hiarc.domain.rating.domain.EventScoreV2;
import com.hiarc.hiarc.domain.rating.domain.RatingV2;
import com.hiarc.hiarc.domain.rating.domain.Season;
import com.hiarc.hiarc.domain.rating.domain.SeasonScoreV2;
import com.hiarc.hiarc.domain.rating.domain.Tier;
import com.hiarc.hiarc.domain.semester.domain.Semester;
import com.hiarc.hiarc.domain.semester.domain.SemesterMember;
import com.hiarc.hiarc.support.IntegrationTestSupport;
import com.hiarc.hiarc.support.fixture.MemberFixture;
import com.hiarc.hiarc.support.fixture.SemesterFixture;
import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;
import java.time.LocalDateTime;
import java.util.List;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

/**
 * {@link RatingQueryService} 의 v2 조회·랭킹 lazy-fill 통합 테스트.
 *
 * <p>lazy-fill 은 <b>읽기 요청 중 쓰기</b>다. 실제로 저장되는지를 확인하려면 영속성 컨텍스트를 비우고 다시 읽어야 하므로 목이 아니라 통합
 * 테스트로 세운다.
 */
class RatingQueryServiceV2Test extends IntegrationTestSupport {

    @Autowired
    private RatingQueryService ratingQueryService;

    @Autowired
    private SeasonScoreV2Repository seasonScoreV2Repository;

    @Autowired
    private EventScoreV2Repository eventScoreV2Repository;

    @PersistenceContext
    private EntityManager em;

    private Semester semester;

    private Semester semester() {
        if (semester == null) {
            semester = em.merge(SemesterFixture.inProgress());
            em.flush();
        }
        return semester;
    }

    private SemesterMember approved(String name, Tier tier, int totalScore) {
        Member member = em.merge(MemberFixture.regularNamed(name));
        RatingV2 rating = RatingV2.createFor(member);
        rating.updateTierAndDivision(tier);
        if (totalScore > 0) {
            rating.increaseScore(totalScore);
        }
        em.persist(rating);
        SemesterMember semesterMember = em.merge(SemesterMember.createApprovedSemesterMember(semester(), member));
        em.flush();
        return semesterMember;
    }

    private Season closedSeason(String description) {
        Season season = Season.createSeason(
                description,
                LocalDateTime.now().minusDays(60),
                LocalDateTime.now().minusDays(30),
                semester());
        em.persist(season);
        em.flush();
        return season;
    }

    private SeasonScoreV2 seasonScore(Season season, SemesterMember semesterMember, Division division, int score) {
        SeasonScoreV2 seasonScore = SeasonScoreV2.createFor(season, semesterMember);
        seasonScore.updateDivision(division == Division.DIV_1 ? Tier.PLATINUM_5 : Tier.GOLD_5);
        if (score > 0) {
            seasonScore.increaseScore(score);
        }
        em.persist(seasonScore);
        em.flush();
        return seasonScore;
    }

    @Nested
    @DisplayName("시즌 랭킹 lazy-fill")
    class SeasonRanking {

        @Test
        @DisplayName("종료 시즌의 랭킹이 비어 있으면 첫 조회에서 채워 저장한다")
        void fillsOnFirstRead() {
            SemesterMember first = approved("일등", Tier.GOLD_5, 100);
            SemesterMember second = approved("이등", Tier.GOLD_5, 100);
            Season season = closedSeason("지난 시즌");
            SeasonScoreV2 firstScore = seasonScore(season, first, Division.DIV_2, 90);
            seasonScore(season, second, Division.DIV_2, 10);
            em.clear();

            RatingV2 rating = em.createQuery("SELECT r FROM RatingV2 r WHERE r.member.id = :id", RatingV2.class)
                    .setParameter("id", first.getMember().getId())
                    .getSingleResult();
            ratingQueryService.getMemberRatingDto(rating);
            em.flush();
            em.clear();

            assertThat(seasonScoreV2Repository
                            .findById(firstScore.getId())
                            .orElseThrow()
                            .getRanking())
                    .isEqualTo(1);
        }

        @Test
        @DisplayName("동점이면 같은 등수를 주고 다음 등수를 건너뛴다 — 구 로직 그대로")
        void denseRankingSkipsAfterTie() {
            SemesterMember a = approved("동점A", Tier.GOLD_5, 100);
            SemesterMember b = approved("동점B", Tier.GOLD_5, 100);
            SemesterMember c = approved("삼등", Tier.GOLD_5, 100);
            Season season = closedSeason("지난 시즌");
            SeasonScoreV2 scoreA = seasonScore(season, a, Division.DIV_2, 50);
            SeasonScoreV2 scoreB = seasonScore(season, b, Division.DIV_2, 50);
            SeasonScoreV2 scoreC = seasonScore(season, c, Division.DIV_2, 10);
            em.clear();

            RatingV2 rating = em.createQuery("SELECT r FROM RatingV2 r WHERE r.member.id = :id", RatingV2.class)
                    .setParameter("id", a.getMember().getId())
                    .getSingleResult();
            ratingQueryService.getMemberRatingDto(rating);
            em.flush();
            em.clear();

            assertThat(seasonScoreV2Repository
                            .findById(scoreA.getId())
                            .orElseThrow()
                            .getRanking())
                    .isEqualTo(1);
            assertThat(seasonScoreV2Repository
                            .findById(scoreB.getId())
                            .orElseThrow()
                            .getRanking())
                    .isEqualTo(1);
            assertThat(seasonScoreV2Repository
                            .findById(scoreC.getId())
                            .orElseThrow()
                            .getRanking())
                    .as("동점 2명 뒤는 2등이 아니라 3등이다")
                    .isEqualTo(3);
        }

        @Test
        @DisplayName("역대 기록에는 10등 이내만 담긴다")
        void keepsTopTenOnly() {
            SemesterMember target = approved("십일등", Tier.GOLD_5, 100);
            Season season = closedSeason("지난 시즌");
            seasonScore(season, target, Division.DIV_2, 0);
            for (int i = 0; i < 10; i++) {
                seasonScore(season, approved("상위" + i, Tier.GOLD_5, 100), Division.DIV_2, 100 - i);
            }
            em.clear();

            RatingV2 rating = em.createQuery("SELECT r FROM RatingV2 r WHERE r.member.id = :id", RatingV2.class)
                    .setParameter("id", target.getMember().getId())
                    .getSingleResult();
            MemberRatingDto dto = ratingQueryService.getMemberRatingDto(rating);

            assertThat(dto.records()).isEmpty();
        }

        @Test
        @DisplayName("전환 직후에는 v2 데이터가 없어 역대 기록이 빈 목록이다 (D11)")
        void emptyRecordsRightAfterMigration() {
            SemesterMember member = approved("신규", Tier.GOLD_5, 42);
            em.clear();

            RatingV2 rating = em.createQuery("SELECT r FROM RatingV2 r WHERE r.member.id = :id", RatingV2.class)
                    .setParameter("id", member.getMember().getId())
                    .getSingleResult();
            MemberRatingDto dto = ratingQueryService.getMemberRatingDto(rating);

            assertThat(dto.records()).isEmpty();
            assertThat(dto.totalScore()).isEqualTo(42);
            assertThat(dto.seasonScore()).as("진행 중인 시즌이 없으면 null 이다 — 구 동작 그대로").isNull();
        }

        @Test
        @DisplayName("디비전이 아직 없는 점수는 랭킹을 매기지 않는다 — 어느 랭킹에 속하는지 알 수 없다")
        void skipsScoresWithoutDivision() {
            SemesterMember target = approved("디비전없음", Tier.GOLD_5, 100);
            Season season = closedSeason("지난 시즌");
            SeasonScoreV2 noDivision = SeasonScoreV2.createFor(season, target);
            noDivision.increaseScore(50);
            em.persist(noDivision);
            em.flush();
            em.clear();

            RatingV2 rating = em.createQuery("SELECT r FROM RatingV2 r WHERE r.member.id = :id", RatingV2.class)
                    .setParameter("id", target.getMember().getId())
                    .getSingleResult();
            List<MemberRatingRecordDto> records =
                    ratingQueryService.getMemberRatingDto(rating).records();

            assertThat(records).isEmpty();
            assertThat(seasonScoreV2Repository
                            .findById(noDivision.getId())
                            .orElseThrow()
                            .getRanking())
                    .isNull();
        }
    }

    @Nested
    @DisplayName("이벤트 랭킹 lazy-fill (D14)")
    class EventRanking {

        private Event event(LocalDateTime start, LocalDateTime end) {
            Season season = closedSeason("시즌");
            Event event = Event.createEvent("이벤트", 2, start, end, season);
            em.persist(event);
            em.flush();
            return event;
        }

        private EventScoreV2 eventScore(Event event, SemesterMember semesterMember, int score) {
            EventScoreV2 eventScore = EventScoreV2.createFor(event, semesterMember);
            if (score > 0) {
                eventScore.increaseScore(score);
            }
            em.persist(eventScore);
            em.flush();
            return eventScore;
        }

        @Test
        @DisplayName("종료된 이벤트의 랭킹을 채운다 — 구 EventScore 에는 없던 쓰기 경로다")
        void fillsClosedEventRanking() {
            Event closed =
                    event(LocalDateTime.now().minusDays(10), LocalDateTime.now().minusDays(5));
            EventScoreV2 high = eventScore(closed, approved("일등", Tier.GOLD_5, 0), 90);
            EventScoreV2 low = eventScore(closed, approved("이등", Tier.GOLD_5, 0), 10);
            em.clear();

            ratingQueryService.fillEventRankingIfClosed(em.find(Event.class, closed.getId()));
            em.flush();
            em.clear();

            assertThat(eventScoreV2Repository
                            .findById(high.getId())
                            .orElseThrow()
                            .getRanking())
                    .isEqualTo(1);
            assertThat(eventScoreV2Repository
                            .findById(low.getId())
                            .orElseThrow()
                            .getRanking())
                    .isEqualTo(2);
        }

        @Test
        @DisplayName("진행 중인 이벤트는 채우지 않는다 — 점수가 계속 변하는 동안의 등수는 의미가 없다")
        void skipsInProgressEvent() {
            Event inProgress =
                    event(LocalDateTime.now().minusDays(1), LocalDateTime.now().plusDays(1));
            EventScoreV2 score = eventScore(inProgress, approved("참가자", Tier.GOLD_5, 0), 50);
            em.clear();

            ratingQueryService.fillEventRankingIfClosed(em.find(Event.class, inProgress.getId()));
            em.flush();
            em.clear();

            assertThat(eventScoreV2Repository
                            .findById(score.getId())
                            .orElseThrow()
                            .getRanking())
                    .isNull();
        }

        @Test
        @DisplayName("이미 채워져 있으면 다시 계산하지 않는다")
        void doesNotRecomputeWhenAlreadyFilled() {
            Event closed =
                    event(LocalDateTime.now().minusDays(10), LocalDateTime.now().minusDays(5));
            EventScoreV2 score = eventScore(closed, approved("참가자", Tier.GOLD_5, 0), 50);
            score.updateRanking(7); // 실제 계산값(1)과 다른 값을 넣어 재계산 여부를 드러낸다
            em.flush();
            em.clear();

            ratingQueryService.fillEventRankingIfClosed(em.find(Event.class, closed.getId()));
            em.flush();
            em.clear();

            assertThat(eventScoreV2Repository
                            .findById(score.getId())
                            .orElseThrow()
                            .getRanking())
                    .isEqualTo(7);
        }

        @Test
        @DisplayName("동점이면 같은 등수를 준다")
        void tiesShareRanking() {
            Event closed =
                    event(LocalDateTime.now().minusDays(10), LocalDateTime.now().minusDays(5));
            EventScoreV2 a = eventScore(closed, approved("동점A", Tier.GOLD_5, 0), 50);
            EventScoreV2 b = eventScore(closed, approved("동점B", Tier.GOLD_5, 0), 50);
            EventScoreV2 c = eventScore(closed, approved("삼등", Tier.GOLD_5, 0), 10);
            em.clear();

            ratingQueryService.fillEventRankingIfClosed(em.find(Event.class, closed.getId()));
            em.flush();
            em.clear();

            assertThat(eventScoreV2Repository.findById(a.getId()).orElseThrow().getRanking())
                    .isEqualTo(1);
            assertThat(eventScoreV2Repository.findById(b.getId()).orElseThrow().getRanking())
                    .isEqualTo(1);
            assertThat(eventScoreV2Repository.findById(c.getId()).orElseThrow().getRanking())
                    .isEqualTo(3);
        }

        @Test
        @DisplayName("null 이벤트는 아무 일도 하지 않는다")
        void nullEventIsNoOp() {
            ratingQueryService.fillEventRankingIfClosed(null);
        }
    }
}
