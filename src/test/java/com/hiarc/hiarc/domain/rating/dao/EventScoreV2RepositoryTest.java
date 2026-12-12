package com.hiarc.hiarc.domain.rating.dao;

import static org.assertj.core.api.Assertions.assertThat;

import com.hiarc.hiarc.domain.member.domain.LegacyMember;
import com.hiarc.hiarc.domain.rating.domain.Event;
import com.hiarc.hiarc.domain.rating.domain.EventScoreV2;
import com.hiarc.hiarc.domain.rating.domain.Season;
import com.hiarc.hiarc.domain.rating.domain.Tier;
import com.hiarc.hiarc.domain.semester.domain.LegacySemesterMember;
import com.hiarc.hiarc.domain.semester.domain.Semester;
import com.hiarc.hiarc.global.config.QueryDslConfig;
import com.hiarc.hiarc.support.EntityPersister;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.boot.jdbc.test.autoconfigure.AutoConfigureTestDatabase;
import org.springframework.boot.jpa.test.autoconfigure.TestEntityManager;
import org.springframework.context.annotation.Import;

/** {@link EventScoreV2Repository} 조회 메서드 통합 테스트. */
@DataJpaTest
@Import(QueryDslConfig.class)
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
class EventScoreV2RepositoryTest {

    @Autowired
    private TestEntityManager em;

    @Autowired
    private EventScoreV2Repository eventScoreV2Repository;

    @Test
    @DisplayName("이벤트와 학기 학회원으로 점수를 찾는다")
    void findsByEventAndSemesterMember() {
        Semester semester = EntityPersister.semester(em, 2026);
        Season season = EntityPersister.season(em, semester);
        Event event = EntityPersister.event(em, season);
        LegacyMember member = EntityPersister.member(em, "회원", Tier.GOLD_5, 0);
        LegacySemesterMember semesterMember = EntityPersister.approvedSemesterMember(em, semester, member);
        EntityPersister.eventScoreV2(em, event, semesterMember, 40);
        em.clear();

        EventScoreV2 found = eventScoreV2Repository
                .findByEventAndSemesterMember(event, semesterMember)
                .orElseThrow();

        assertThat(found.getScore()).isEqualTo(40);
        assertThat(found.getRanking())
                .as("랭킹은 이벤트 종료 후 lazy-fill 대상이라 처음에는 비어 있다")
                .isNull();
    }

    @Test
    @DisplayName("점수가 없는 학회원이면 비어 있다 — 배치의 '없으면 생성' 분기가 이 결과에 걸린다")
    void returnsEmptyWhenAbsent() {
        Semester semester = EntityPersister.semester(em, 2026);
        Season season = EntityPersister.season(em, semester);
        Event event = EntityPersister.event(em, season);
        LegacyMember member = EntityPersister.member(em, "무득점", Tier.GOLD_5, 0);
        LegacySemesterMember semesterMember = EntityPersister.approvedSemesterMember(em, semester, member);
        em.clear();

        assertThat(eventScoreV2Repository.findByEventAndSemesterMember(event, semesterMember))
                .isEmpty();
    }

    @Test
    @DisplayName("랭킹 쓰기가 영속화된다 — 구 EventScore 에는 이 경로가 없어 컬럼이 죽어 있었다")
    void persistsRanking() {
        Semester semester = EntityPersister.semester(em, 2026);
        Season season = EntityPersister.season(em, semester);
        Event event = EntityPersister.event(em, season);
        LegacyMember member = EntityPersister.member(em, "회원", Tier.GOLD_5, 0);
        LegacySemesterMember semesterMember = EntityPersister.approvedSemesterMember(em, semester, member);
        EventScoreV2 score = EntityPersister.eventScoreV2(em, event, semesterMember, 40);

        score.updateRanking(1);
        em.flush();
        em.clear();

        assertThat(eventScoreV2Repository
                        .findByEventAndSemesterMember(event, semesterMember)
                        .orElseThrow()
                        .getRanking())
                .isEqualTo(1);
    }
}
