package com.hiarc.hiarc.support;

import com.hiarc.hiarc.domain.member.domain.Member;
import com.hiarc.hiarc.domain.rating.domain.Division;
import com.hiarc.hiarc.domain.rating.domain.Event;
import com.hiarc.hiarc.domain.rating.domain.EventScore;
import com.hiarc.hiarc.domain.rating.domain.EventScoreV2;
import com.hiarc.hiarc.domain.rating.domain.Rating;
import com.hiarc.hiarc.domain.rating.domain.RatingV2;
import com.hiarc.hiarc.domain.rating.domain.Season;
import com.hiarc.hiarc.domain.rating.domain.SeasonScore;
import com.hiarc.hiarc.domain.rating.domain.SeasonScoreV2;
import com.hiarc.hiarc.domain.rating.domain.Tier;
import com.hiarc.hiarc.domain.semester.domain.Semester;
import com.hiarc.hiarc.domain.semester.domain.SemesterMember;
import com.hiarc.hiarc.domain.semester.domain.SemesterType;
import com.hiarc.hiarc.support.fixture.MemberFixture;
import java.time.LocalDateTime;
import org.springframework.boot.jpa.test.autoconfigure.TestEntityManager;

/**
 * {@code @DataJpaTest} 리포지토리 통합 테스트에서 레이팅 랭킹 그래프(Member+Rating, Semester, SemesterMember, Season/Event, Score)를
 * 영속화하기 위한 공용 헬퍼. 각 리포지토리 테스트가 자신의 {@link TestEntityManager} 를 전달한다.
 */
public final class EntityPersister {

    private EntityPersister() {}

    /** 주어진 티어(→디비전)와 총점을 가진 REGULAR 회원 + Rating(cascade)을 영속화한다. */
    public static Member member(TestEntityManager em, String name, Tier tier, int totalScore) {
        Member member = MemberFixture.regularNamed(name);
        Rating rating = member.getRating();
        rating.updateTierAndDivision(tier);
        if (totalScore > 0) {
            rating.increaseScore(totalScore);
        }
        return em.persistAndFlush(member);
    }

    public static Semester semester(TestEntityManager em, int year) {
        return em.persistAndFlush(Semester.createSemester(year, SemesterType.FIRST));
    }

    /** 영속화한 {@link SemesterMember} 를 돌려준다 — 점수 v2 가 이 참조를 필요로 한다(구 점수는 {@code Rating} 을 참조했다). */
    public static SemesterMember approvedSemesterMember(TestEntityManager em, Semester semester, Member member) {
        return em.persistAndFlush(SemesterMember.createApprovedSemesterMember(semester, member));
    }

    public static Season season(TestEntityManager em, Semester semester) {
        return em.persistAndFlush(Season.createSeason(
                "시즌", LocalDateTime.now().minusDays(1), LocalDateTime.now().plusDays(30), semester));
    }

    public static SeasonScore seasonScore(TestEntityManager em, Season season, Member member, int score) {
        SeasonScore seasonScore = SeasonScore.createSeasonScore(season, member.getRating());
        if (score > 0) {
            seasonScore.increaseScore(score);
        }
        return em.persistAndFlush(seasonScore);
    }

    public static Event event(TestEntityManager em, Season season) {
        return em.persistAndFlush(Event.createEvent(
                "이벤트", 2, LocalDateTime.now().minusDays(1), LocalDateTime.now().plusDays(30), season));
    }

    public static EventScore eventScore(TestEntityManager em, Event event, Member member, int score) {
        EventScore eventScore = EventScore.createEventScore(event, member.getRating());
        if (score > 0) {
            eventScore.increaseScore(score);
        }
        return em.persistAndFlush(eventScore);
    }

    // --- 레이팅 v2 ---
    //
    // 구 헬퍼와 나란히 둔다. 전환이 끝날 때까지 두 그래프가 공존하고(구 3테이블은 아카이브),
    // 두 벌을 같은 파일에서 보면 "무엇이 무엇으로 바뀌었는지" 가 드러난다.

    /** 주어진 티어(→디비전)와 총점을 가진 {@link RatingV2} 를 영속화한다. {@code member} 는 이미 영속 상태여야 한다. */
    public static RatingV2 ratingV2(TestEntityManager em, Member member, Tier tier, int totalScore) {
        RatingV2 rating = RatingV2.createFor(member);
        rating.updateTierAndDivision(tier);
        if (totalScore > 0) {
            rating.increaseScore(totalScore);
        }
        return em.persistAndFlush(rating);
    }

    public static SeasonScoreV2 seasonScoreV2(
            TestEntityManager em, Season season, SemesterMember semesterMember, Division division, int score) {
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
            TestEntityManager em, Event event, SemesterMember semesterMember, int score) {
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
