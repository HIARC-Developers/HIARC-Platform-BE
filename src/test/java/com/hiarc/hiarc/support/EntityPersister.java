package com.hiarc.hiarc.support;

import com.hiarc.hiarc.domain.member.domain.LegacyMember;
import com.hiarc.hiarc.domain.rating.domain.Division;
import com.hiarc.hiarc.domain.rating.domain.Event;
import com.hiarc.hiarc.domain.rating.domain.EventScoreV2;
import com.hiarc.hiarc.domain.rating.domain.RatingV2;
import com.hiarc.hiarc.domain.rating.domain.Season;
import com.hiarc.hiarc.domain.rating.domain.SeasonScoreV2;
import com.hiarc.hiarc.domain.rating.domain.Tier;
import com.hiarc.hiarc.domain.semester.domain.LegacySemesterMember;
import com.hiarc.hiarc.domain.semester.domain.Semester;
import com.hiarc.hiarc.domain.semester.domain.SemesterType;
import com.hiarc.hiarc.support.fixture.LegacyFixture;
import java.time.LocalDateTime;
import org.springframework.boot.jpa.test.autoconfigure.TestEntityManager;

/**
 * {@code @DataJpaTest} 리포지토리 통합 테스트에서 레이팅 랭킹 그래프(구 회원+레이팅 v2, Semester, 구 학회원, Season/Event, Score)를
 * 영속화하기 위한 공용 헬퍼. 각 리포지토리 테스트가 자신의 {@link TestEntityManager} 를 전달한다.
 *
 * <p>레이팅 v2 는 #197 이 새 레이팅으로 옮기기 전까지 구 회원({@link LegacyMember})·구 학회원({@link LegacySemesterMember})에 묶여 있다.
 */
public final class EntityPersister {

    private EntityPersister() {}

    /**
     * REGULAR 구 회원을 영속화한다.
     *
     * <p>레이팅이 필요한 테스트는 {@link #ratingV2(TestEntityManager, LegacyMember, Tier, int)} 를 이어서 부른다. 티어·총점 인자는
     * 호출부의 의도를 읽기 쉽게 남겨 두지만 회원 자체에는 쓰이지 않는다.
     */
    public static LegacyMember member(TestEntityManager em, String name, Tier tier, int totalScore) {
        return em.persistAndFlush(LegacyFixture.member(name));
    }

    public static Semester semester(TestEntityManager em, int year) {
        return em.persistAndFlush(Semester.createSemester(year, SemesterType.FIRST));
    }

    /** 영속화한 {@link LegacySemesterMember} 를 돌려준다 — 점수 v2 가 이 참조를 필요로 한다. */
    public static LegacySemesterMember approvedSemesterMember(
            TestEntityManager em, Semester semester, LegacyMember member) {
        return em.persistAndFlush(LegacyFixture.approvedSemesterMember(semester, member));
    }

    public static Season season(TestEntityManager em, Semester semester) {
        return em.persistAndFlush(Season.createSeason(
                "시즌", LocalDateTime.now().minusDays(1), LocalDateTime.now().plusDays(30), semester));
    }

    public static Event event(TestEntityManager em, Season season) {
        return em.persistAndFlush(Event.createEvent(
                "이벤트", 2, LocalDateTime.now().minusDays(1), LocalDateTime.now().plusDays(30), season));
    }

    /** 주어진 티어(→디비전)와 총점을 가진 {@link RatingV2} 를 영속화한다. {@code member} 는 이미 영속 상태여야 한다. */
    public static RatingV2 ratingV2(TestEntityManager em, LegacyMember member, Tier tier, int totalScore) {
        RatingV2 rating = RatingV2.createFor(member);
        rating.updateTierAndDivision(tier);
        if (totalScore > 0) {
            rating.increaseScore(totalScore);
        }
        return em.persistAndFlush(rating);
    }

    public static SeasonScoreV2 seasonScoreV2(
            TestEntityManager em, Season season, LegacySemesterMember semesterMember, Division division, int score) {
        SeasonScoreV2 seasonScore = SeasonScoreV2.createFor(season, semesterMember);
        if (division != null) {
            seasonScore.updateDivision(divisionAnchorTier(division));
        }
        if (score > 0) {
            seasonScore.increaseScore(score);
        }
        return em.persistAndFlush(seasonScore);
    }

    public static EventScoreV2 eventScoreV2(
            TestEntityManager em, Event event, LegacySemesterMember semesterMember, int score) {
        EventScoreV2 eventScore = EventScoreV2.createFor(event, semesterMember);
        if (score > 0) {
            eventScore.increaseScore(score);
        }
        return em.persistAndFlush(eventScore);
    }

    /**
     * 디비전을 직접 넣을 수 없어(엔티티가 {@code Tier} 만 받는다) 해당 디비전의 대표 티어로 우회한다.
     *
     * <p>{@code SeasonScoreV2.updateDivision} 이 {@code Tier} 를 받는 것은 <b>디비전 판정을
     * {@code Tier.toDivision()} 한 곳으로 묶어 두기 위해서다</b>. 테스트 편의를 위해 세터를 뚫으면 그 통제가 깨지므로 픽스처가 대신 우회한다.
     */
    private static Tier divisionAnchorTier(Division division) {
        return switch (division) {
            case DIV_1 -> Tier.PLATINUM_5;
            case DIV_2 -> Tier.GOLD_5;
            case DIV_3 -> Tier.SILVER_5;
        };
    }
}
