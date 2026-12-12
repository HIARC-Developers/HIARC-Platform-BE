package com.hiarc.hiarc.domain.rating.dao;

import com.hiarc.hiarc.domain.member.domain.LegacyMember;
import com.hiarc.hiarc.domain.rating.domain.Event;
import com.hiarc.hiarc.domain.rating.domain.EventScoreV2;
import com.hiarc.hiarc.domain.semester.domain.LegacySemesterMember;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

public interface EventScoreV2Repository extends JpaRepository<EventScoreV2, Long>, EventScoreV2RepositoryCustom {

    Optional<EventScoreV2> findByEventAndSemesterMember(Event event, LegacySemesterMember semesterMember);

    /** 이벤트 랭킹 lazy-fill 이 쓰는 목록. 동점 동순위를 매기려면 점수 순으로 전량이 필요하다. */
    List<EventScoreV2> findAllByEventOrderByScoreDesc(Event event);

    /** 회원의 해당 이벤트 점수. {@link SemesterMember} 를 손에 들고 있지 않은 조회 경로용이다. */
    @Query("""
            SELECT es
            FROM EventScoreV2 es
            JOIN es.semesterMember sm
            WHERE es.event = :event AND sm.member = :member
            """)
    Optional<EventScoreV2> findByEventAndMember(Event event, LegacyMember member);
}
