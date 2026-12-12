package com.hiarc.hiarc.domain.rating.dao;

import com.hiarc.hiarc.domain.rating.domain.SolvedProblemV3;
import java.util.Collection;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

public interface SolvedProblemV3Repository extends JpaRepository<SolvedProblemV3, Long> {

    /**
     * 이번에 반영할 문제들 중 원장에 이미 있는 행. 한 번의 쿼리로 읽어 반영 전에 거른다.
     *
     * <p>{@code sub_id} 는 거의 항상 빈 문자열이라 {@code problem_id} 로만 좁힌다. 호출자가 {@code (problem_id, sub_id)} 로 다시
     * 맞춘다.
     */
    @Query("""
            SELECT sp
            FROM SolvedProblemV3 sp
            WHERE sp.member.id = :memberV3Id AND sp.problemId IN :problemIds
            """)
    List<SolvedProblemV3> findAllByMemberIdAndProblemIdIn(Long memberV3Id, Collection<Integer> problemIds);
}
