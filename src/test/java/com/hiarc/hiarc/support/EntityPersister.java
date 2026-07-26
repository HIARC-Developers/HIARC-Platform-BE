package com.hiarc.hiarc.support;

import com.hiarc.hiarc.domain.common.role.AdminRole;
import com.hiarc.hiarc.domain.common.role.MemberRole;
import com.hiarc.hiarc.domain.member.domain.Member;
import com.hiarc.hiarc.domain.rating.domain.Event;
import com.hiarc.hiarc.domain.rating.domain.EventScore;
import com.hiarc.hiarc.domain.rating.domain.Rating;
import com.hiarc.hiarc.domain.rating.domain.Season;
import com.hiarc.hiarc.domain.rating.domain.SeasonScore;
import com.hiarc.hiarc.domain.rating.domain.Tier;
import com.hiarc.hiarc.domain.semester.domain.Semester;
import com.hiarc.hiarc.domain.semester.domain.SemesterMember;
import com.hiarc.hiarc.domain.semester.domain.SemesterType;
import java.time.LocalDateTime;
import org.springframework.boot.test.autoconfigure.orm.jpa.TestEntityManager;

/**
 * {@code @DataJpaTest} 리포지토리 통합 테스트에서 레이팅 랭킹 그래프(Member+Rating, Semester, SemesterMember, Season/Event, Score)를
 * 영속화하기 위한 공용 헬퍼. 각 리포지토리 테스트가 자신의 {@link TestEntityManager} 를 전달한다.
 */
public final class EntityPersister {

    private EntityPersister() {}

    /** 주어진 티어(→디비전)와 총점을 가진 REGULAR 회원 + Rating(cascade)을 영속화한다. */
    public static Member member(TestEntityManager em, String name, Tier tier, int totalScore) {
        Rating rating = Rating.createEmptyRating();
        rating.updateTierAndDivision(tier);
        if (totalScore > 0) {
            rating.increaseScore(totalScore);
        }
        Member member = Member.builder()
                .name(name)
                .bojHandle(name + "_handle")
                .email(name + "@hiarc.test")
                .memberRole(MemberRole.REGULAR)
                .adminRole(AdminRole.NONE)
                .isDoubleMajor(false)
                .rating(rating)
                .build();
        return em.persistAndFlush(member);
    }

    public static Semester semester(TestEntityManager em, int year) {
        return em.persistAndFlush(Semester.createSemester(year, SemesterType.FIRST));
    }

    public static void approvedSemesterMember(TestEntityManager em, Semester semester, Member member) {
        em.persistAndFlush(SemesterMember.createApprovedSemesterMember(semester, member));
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
}
