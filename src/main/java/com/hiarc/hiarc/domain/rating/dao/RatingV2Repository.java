package com.hiarc.hiarc.domain.rating.dao;

import com.hiarc.hiarc.domain.member.domain.Member;
import com.hiarc.hiarc.domain.rating.domain.RatingV2;
import java.time.LocalDate;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;

public interface RatingV2Repository extends JpaRepository<RatingV2, Long>, RatingV2RepositoryCustom {

    Optional<RatingV2> findByMember(Member member);

    /**
     * 핸들로 레이팅을 찾는다.
     *
     * <p><b>{@code IgnoreCase} 인 이유:</b> LinearSolve 는 핸들 조회를 대소문자 무관으로 받고 응답에 정규화된 핸들을 준다. 배치가 응답을
     * 회원에 되매길 때 대소문자가 달라 못 찾는 일이 없어야 한다. 이슈 1 이 애플리케이션 전체를 {@code IgnoreCase} 로 일원화했고
     * ({@code MemberRepository.findByLinearSolveHandleIgnoreCase}) V7 이 {@code lower(linear_solve_handle)} 유니크
     * 인덱스로 DB 축까지 맞춰 뒀다 — 그래서 이 조회는 결정적이다.
     */
    Optional<RatingV2> findByMemberLinearSolveHandleIgnoreCase(String linearSolveHandle);

    /** 배치가 학기 학회원 목록의 레이팅을 한 번에 읽는 경로. N+1 을 피한다. */
    List<RatingV2> findAllByMemberIn(Collection<Member> members);

    /**
     * 06:00 일일 초기화 — 일일 점수를 0 으로 되돌리고 스트릭을 하루 넘긴다.
     *
     * <p><b>이 쿼리가 스트릭 하루 넘김의 정본이다.</b> 같은 로직이 {@code Streak.advanceOneDay()} 에도 한 벌 있었지만 호출자가
     * 하나도 없었고, 두 벌을 두면 한쪽만 고쳐질 수 있어 삭제했다. 규칙은 다음 네 가지다.
     *
     * <ul>
     *   <li>어제 풀었으면({@code streakData} 첫 글자가 {@code '1'}) 현재 스트릭과 시작일을 <b>유지</b>한다.
     *   <li>어제 풀지 않았으면 현재 스트릭을 {@code 0} 으로, 시작일을 오늘로 되돌린다.
     *   <li>{@code streakData} 를 오른쪽으로 한 칸 민다 — 맨 앞에 {@code '0'} 을 붙이고 뒤 한 글자를 버려 365 자를 유지한다.
     *   <li>기준일을 오늘로 갱신한다.
     * </ul>
     *
     * <p>엔티티를 순회하지 않고 벌크로 처리한다 — 전 회원 대상이라 영속성 컨텍스트에 올릴 이유가 없다. {@code clearAutomatically} 로
     * 1차 캐시를 비워, 갱신 전 값을 들고 있는 엔티티가 남지 않게 한다.
     *
     * <p>구 {@code RatingRepository} 의 같은 이름 메서드는 이제 호출되지 않는다 — 구 {@code rating} 테이블은 아카이브다.
     */
    @Modifying(clearAutomatically = true)
    @Query("""
            UPDATE RatingV2 r
            SET
                r.dailyScore = 0,
                r.streak.currentStreak =
                    CASE
                        WHEN SUBSTRING(r.streak.streakData, 1, 1) = '1'
                            THEN r.streak.currentStreak
                            ELSE 0
                    END,
                r.streak.startedAt =
                    CASE
                        WHEN SUBSTRING(r.streak.streakData, 1, 1) = '1'
                            THEN r.streak.startedAt
                            ELSE :today
                    END,
                r.streak.streakData = CONCAT('0', SUBSTRING(r.streak.streakData, 1, 364)),
                r.streak.dataBasedAt = :today
            """)
    void resetAllDailyScoreAndStreak(LocalDate today);
}
