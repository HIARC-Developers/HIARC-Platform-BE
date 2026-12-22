package com.hiarc.hiarc.domain.rating.dao;

import com.hiarc.hiarc.domain.member.domain.MemberV3;
import com.hiarc.hiarc.domain.rating.domain.Division;
import com.hiarc.hiarc.domain.rating.domain.Season;
import com.hiarc.hiarc.domain.rating.domain.SeasonScoreV3;
import com.hiarc.hiarc.domain.semester.domain.SemesterMemberV3;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

public interface SeasonScoreV3Repository extends JpaRepository<SeasonScoreV3, Long>, SeasonScoreV3RepositoryCustom {

    Optional<SeasonScoreV3> findBySeasonAndSemesterMember(Season season, SemesterMemberV3 semesterMember);

    /**
     * 학회원을 들고 있지 않은 경로(프로필 조회 등)용. 시즌은 학기 하나에 속하고 회원의 학회원 행은 학기당 하나라,
     * {@code (season_id, semester_member_v3_id)} 유니크와 함께 결과가 하나임을 보장
     */
    @Query("""
            SELECT ss
            FROM SeasonScoreV3 ss
            JOIN ss.semesterMember sm
            WHERE ss.season = :season AND sm.member = :member
            """)
    Optional<SeasonScoreV3> findBySeasonAndMember(Season season, MemberV3 member);

    List<SeasonScoreV3> findAllBySeasonAndDivisionOrderByScoreDesc(Season season, Division division);

    /**
     * 회원의 생애 전체 시즌 기록. 점수가 학회원에 달려 학기마다 행이 갈라지므로 {@code semesterMember.member} 로 묶고
     * 학기 조건은 의도적으로 생략. 정렬과 표시에 쓰는 시즌만 N+1 방지를 위해 fetch({@code semesterMember} 는 필터용)
     */
    @Query("""
            SELECT ss
            FROM SeasonScoreV3 ss
            JOIN FETCH ss.season s
            JOIN ss.semesterMember sm
            WHERE sm.member = :member
            ORDER BY s.dateTimeRange.startDateTime DESC
            """)
    List<SeasonScoreV3> findAllByMember(MemberV3 member);
}
