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
     * 회원의 해당 시즌 점수. 프로필 조회처럼 학회원을 손에 들고 있지 않은 경로용이다.
     *
     * <p>결과가 하나임은 {@code (season_id, semester_member_v3_id)} 유니크와 "한 회원은 한 학기에 학회원 행 하나" 라는 성질이 함께
     * 보장한다. 시즌은 학기 하나에 속한다.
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
     * 회원의 <b>생애 전체</b> 시즌 기록. 프로필의 '역대 시즌' 목록을 만든다.
     *
     * <p><b>학기를 가로지르는 것이 의도다.</b> 점수가 학회원에 달려 학기마다 행이 갈라지므로 {@code semesterMember.member} 로 되짚어
     * 묶는다. 학기 조건을 일부러 걸지 않는다.
     *
     * <p>{@code JOIN FETCH ss.season} 은 정렬 키({@code season.dateTimeRange.startDateTime})와 표시에 시즌이 모두 필요하므로
     * N+1 을 막는다. {@code semesterMember} 는 필터에만 쓰이고 결과에 드러나지 않아 fetch 하지 않는다.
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
