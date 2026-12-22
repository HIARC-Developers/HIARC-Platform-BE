package com.hiarc.hiarc.domain.rating.dao;

import com.hiarc.hiarc.domain.member.domain.MemberV3;
import com.hiarc.hiarc.domain.rating.domain.Event;
import com.hiarc.hiarc.domain.rating.domain.EventScoreV3;
import com.hiarc.hiarc.domain.semester.domain.SemesterMemberV3;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

public interface EventScoreV3Repository extends JpaRepository<EventScoreV3, Long>, EventScoreV3RepositoryCustom {

    Optional<EventScoreV3> findByEventAndSemesterMember(Event event, SemesterMemberV3 semesterMember);

    /** 이벤트 랭킹 지연 채움용. 동점 동순위를 매기려면 점수순 전체 목록 필요 */
    List<EventScoreV3> findAllByEventOrderByScoreDesc(Event event);

    /** 학회원({@code SemesterMemberV3}) 없이 회원으로 찾는 조회용 */
    @Query("""
            SELECT es
            FROM EventScoreV3 es
            JOIN es.semesterMember sm
            WHERE es.event = :event AND sm.member = :member
            """)
    Optional<EventScoreV3> findByEventAndMember(Event event, MemberV3 member);
}
