package com.hiarc.hiarc.domain.rating.dao;

import com.hiarc.hiarc.domain.member.domain.LegacyMember;
import com.hiarc.hiarc.domain.rating.domain.Division;
import com.hiarc.hiarc.domain.rating.domain.Season;
import com.hiarc.hiarc.domain.rating.domain.SeasonScoreV2;
import com.hiarc.hiarc.domain.semester.domain.LegacySemesterMember;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

public interface SeasonScoreV2Repository extends JpaRepository<SeasonScoreV2, Long>, SeasonScoreV2RepositoryCustom {

    Optional<SeasonScoreV2> findBySeasonAndSemesterMember(Season season, LegacySemesterMember semesterMember);

    /**
     * 회원의 해당 시즌 점수. 프로필 조회처럼 {@link SemesterMember} 를 손에 들고 있지 않은 경로용이다.
     *
     * <p>결과가 하나임은 {@code (season_id, semester_member_id)} 유니크 인덱스와 "한 회원은 한 학기에 하나의
     * {@link SemesterMember} 를 갖는다" 는 성질이 함께 보장한다 — 시즌은 학기 하나에 속한다.
     */
    @Query("""
            SELECT ss
            FROM SeasonScoreV2 ss
            JOIN ss.semesterMember sm
            WHERE ss.season = :season AND sm.member = :member
            """)
    Optional<SeasonScoreV2> findBySeasonAndMember(Season season, LegacyMember member);

    List<SeasonScoreV2> findAllBySeasonAndDivisionOrderByScoreDesc(Season season, Division division);

    /**
     * 회원의 <b>생애 전체</b> 시즌 기록. 프로필의 '역대 시즌' 목록을 만든다.
     *
     * <p><b>학기를 가로지르는 것이 의도다.</b> 구 {@code SeasonScoreRepository.findAllByRating} 은 회원당 {@code Rating} 이
     * 하나뿐이라 자연히 cross-semester 였다. v2 는 점수가 {@link SemesterMember} 에 달려 학기마다 행이 갈라지므로, 같은 시맨틱을 유지하려면
     * {@code semesterMember.member} 로 되짚어 묶어야 한다 — 그래서 학기 조건을 <b>일부러 걸지 않는다</b>.
     *
     * <p>{@code JOIN FETCH ss.season} 은 정렬 키({@code season.dateTimeRange.startDateTime})와 표시에 시즌이 모두 필요하므로
     * N+1 을 막는다. {@code semesterMember} 는 필터에만 쓰이고 결과에 드러나지 않아 fetch 하지 않는다.
     */
    @Query("""
            SELECT ss
            FROM SeasonScoreV2 ss
            JOIN FETCH ss.season s
            JOIN ss.semesterMember sm
            WHERE sm.member = :member
            ORDER BY s.dateTimeRange.startDateTime DESC
            """)
    List<SeasonScoreV2> findAllByMember(LegacyMember member);
}
