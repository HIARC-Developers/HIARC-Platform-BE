package com.hiarc.hiarc.domain.rating.dao;

import com.hiarc.hiarc.domain.rating.domain.SolvedProblemV3;
import java.util.Collection;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

public interface SolvedProblemV3Repository extends JpaRepository<SolvedProblemV3, Long> {

    /**
     * 반영 전에 거르기 위해 이번 문제들의 기존 원장 행을 한 번에 조회. {@code sub_id} 는 거의 항상 빈 문자열이라
     * {@code problem_id} 로만 좁히므로, 호출자가 {@code (problem_id, sub_id)} 로 다시 대조 필요
     */
    @Query("""
            SELECT sp
            FROM SolvedProblemV3 sp
            WHERE sp.member.id = :memberV3Id AND sp.problemId IN :problemIds
            """)
    List<SolvedProblemV3> findAllByMemberIdAndProblemIdIn(Long memberV3Id, Collection<Integer> problemIds);
}
