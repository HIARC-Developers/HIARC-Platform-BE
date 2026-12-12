package com.hiarc.hiarc.support;

import com.hiarc.hiarc.domain.member.domain.LegacyMember;
import com.hiarc.hiarc.domain.member.domain.MemberV3;
import com.hiarc.hiarc.domain.rating.domain.Division;
import com.hiarc.hiarc.domain.rating.domain.Event;
import com.hiarc.hiarc.domain.rating.domain.EventScoreV3;
import com.hiarc.hiarc.domain.rating.domain.RatingV3;
import com.hiarc.hiarc.domain.rating.domain.Season;
import com.hiarc.hiarc.domain.rating.domain.SeasonScoreV3;
import com.hiarc.hiarc.domain.rating.domain.Tier;
import com.hiarc.hiarc.domain.semester.domain.Semester;
import com.hiarc.hiarc.domain.semester.domain.SemesterMemberV3;
import com.hiarc.hiarc.domain.semester.domain.SemesterType;
import com.hiarc.hiarc.support.fixture.MemberFixture;
import java.time.LocalDateTime;
import org.springframework.boot.jpa.test.autoconfigure.TestEntityManager;

/**
 * {@code @DataJpaTest} 리포지토리 통합 테스트에서 레이팅 랭킹 그래프(회원+레이팅 V3, Semester, 학회원, Season/Event, Score)를 영속화하기
 * 위한 공용 헬퍼. 각 리포지토리 테스트가 자신의 {@link TestEntityManager} 를 전달한다.
 *
 * <p>{@link #rewindToLegacy} 만 전환 전 회원({@link LegacyMember})을 다룬다. 콘텐츠 테이블의 구 회원 참조를 시험하는 테스트가 쓴다.
 */
public final class EntityPersister {

    private EntityPersister() {}

    /**
     * 정회원을 영속화한다. 핸들은 {@code name_handle} 이다.
     *
     * <p>레이팅이 필요한 테스트는 {@link #ratingV3(TestEntityManager, MemberV3, Tier, int)} 를 이어서 부른다. 티어·총점 인자는 호출부의
     * 의도를 읽기 쉽게 남겨 두지만 회원 자체에는 쓰이지 않는다.
     */
    public static MemberV3 member(TestEntityManager em, String name, Tier tier, int totalScore) {
        return em.persistAndFlush(MemberFixture.regularNamed(name));
    }

    /**
     * 콘텐츠 행을 전환 전 상태로 돌린다. 새 회원 참조 컬럼을 비우고 구 회원 참조 컬럼을 채운다.
     *
     * <p>구 참조는 엔티티에서 {@code insertable = false, updatable = false} 라 JPA 로는 쓸 수 없어 SQL 로 바꾼다. 바꾼 뒤 영속성
     * 컨텍스트를 비우므로, 호출 전에 쥐고 있던 엔티티는 다시 읽어야 한다.
     *
     * @param table 콘텐츠 테이블(예: {@code student})
     * @param idColumn 그 테이블의 PK 컬럼
     * @param v3Column 새 회원 참조 컬럼(예: {@code member_v3_id})
     * @param legacyColumn 구 회원 참조 컬럼(예: {@code member_id})
     */
    public static void rewindToLegacy(
            TestEntityManager em,
            String table,
            String idColumn,
            Long id,
            String v3Column,
            String legacyColumn,
            LegacyMember legacyMember) {
        em.flush();
        int updated = em.getEntityManager()
                .createNativeQuery("UPDATE " + table + " SET " + v3Column + " = NULL, " + legacyColumn
                        + " = :legacy WHERE " + idColumn + " = :id")
                .setParameter("legacy", legacyMember.getId())
                .setParameter("id", id)
                .executeUpdate();
        if (updated != 1) {
            throw new IllegalStateException(table + "." + idColumn + "=" + id + " 행이 없다");
        }
        em.clear();
    }

    public static Semester semester(TestEntityManager em, int year) {
        return em.persistAndFlush(Semester.createSemester(year, SemesterType.FIRST));
    }

    public static SemesterMemberV3 approvedSemesterMember(TestEntityManager em, Semester semester, MemberV3 member) {
        return em.persistAndFlush(SemesterMemberV3.createApprovedSemesterMember(semester, member));
    }

    public static Season season(TestEntityManager em, Semester semester) {
        return em.persistAndFlush(Season.createSeason(
                "시즌", LocalDateTime.now().minusDays(1), LocalDateTime.now().plusDays(30), semester));
    }

    public static Event event(TestEntityManager em, Season season) {
        return em.persistAndFlush(Event.createEvent(
                "이벤트", 2, LocalDateTime.now().minusDays(1), LocalDateTime.now().plusDays(30), season));
    }

    /** 주어진 티어(→디비전)와 총점을 가진 {@link RatingV3} 를 영속화한다. {@code member} 는 이미 영속 상태여야 한다. */
    public static RatingV3 ratingV3(TestEntityManager em, MemberV3 member, Tier tier, int totalScore) {
        RatingV3 rating = RatingV3.createFor(member);
        rating.updateTier(tier, null);
        if (totalScore > 0) {
            rating.increaseScore(totalScore);
        }
        return em.persistAndFlush(rating);
    }

    public static SeasonScoreV3 seasonScoreV3(
            TestEntityManager em, Season season, SemesterMemberV3 semesterMember, Division division, int score) {
        SeasonScoreV3 seasonScore = SeasonScoreV3.createFor(season, semesterMember);
        if (division != null) {
            seasonScore.updateDivision(divisionAnchorTier(division));
        }
        if (score > 0) {
            seasonScore.increaseScore(score);
        }
        return em.persistAndFlush(seasonScore);
    }

    public static EventScoreV3 eventScoreV3(
            TestEntityManager em, Event event, SemesterMemberV3 semesterMember, int score) {
        EventScoreV3 eventScore = EventScoreV3.createFor(event, semesterMember);
        if (score > 0) {
            eventScore.increaseScore(score);
        }
        return em.persistAndFlush(eventScore);
    }

    /**
     * 디비전을 직접 넣을 수 없어(엔티티가 {@code Tier} 만 받는다) 해당 디비전의 대표 티어로 우회한다.
     *
     * <p>{@code SeasonScoreV3.updateDivision} 이 {@code Tier} 를 받는 것은 <b>디비전 판정을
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
