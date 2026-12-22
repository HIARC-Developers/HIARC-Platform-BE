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

/** {@code @DataJpaTest} 용 레이팅 랭킹 그래프 영속화 헬퍼. 전환 전 회원({@link LegacyMember})은 {@link #rewindToLegacy} 에서만 사용 */
public final class EntityPersister {

    private EntityPersister() {}

    /**
     * 정회원 영속화. 핸들은 {@code name_handle}. 티어·총점 인자는 호출부의 의도 표시일 뿐 회원에 반영되지 않으므로,
     * 레이팅이 필요하면 {@link #ratingV3(TestEntityManager, MemberV3, Tier, int)} 를 이어서 호출
     */
    public static MemberV3 member(TestEntityManager em, String name, Tier tier, int totalScore) {
        return em.persistAndFlush(MemberFixture.regularNamed(name));
    }

    /**
     * 콘텐츠 행의 새 회원 참조를 비우고 구 회원 참조를 채워 전환 전 상태로 변환. 구 참조는 JPA 매핑이 읽기 전용이라 SQL 사용.
     * 영속성 컨텍스트를 비우므로 호출 전에 쥐고 있던 엔티티는 다시 조회 필요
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

    /** 디비전은 티어에서 파생. {@code member} 는 이미 영속 상태여야 함 */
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
     * 엔티티가 {@code Tier} 만 받으므로 디비전의 대표 티어로 우회. 디비전 판정을 {@code Tier.toDivision()} 한 곳으로
     * 묶는 통제가 깨지지 않도록 테스트용 세터 추가 금지
     */
    private static Tier divisionAnchorTier(Division division) {
        return switch (division) {
            case DIV_1 -> Tier.PLATINUM_5;
            case DIV_2 -> Tier.GOLD_5;
            case DIV_3 -> Tier.SILVER_5;
        };
    }
}
