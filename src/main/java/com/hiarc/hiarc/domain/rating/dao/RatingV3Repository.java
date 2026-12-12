package com.hiarc.hiarc.domain.rating.dao;

import com.hiarc.hiarc.domain.member.domain.MemberV3;
import com.hiarc.hiarc.domain.rating.domain.RatingV3;
import jakarta.persistence.LockModeType;
import java.time.LocalDate;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;

public interface RatingV3Repository extends JpaRepository<RatingV3, Long>, RatingV3RepositoryCustom {

    Optional<RatingV3> findByMember(MemberV3 member);

    Optional<RatingV3> findByMemberId(Long memberV3Id);

    /**
     * 갱신 결과를 쓰는 트랜잭션이 잡는 행 잠금.
     *
     * <p>06:00 일일 초기화({@link #resetAllDailyScoreAndStreak})는 벌크 UPDATE 라 엔티티를 거치지 않는다. 갱신이 초기화 전에 읽은 엔티티를
     * 초기화 뒤에 저장하면 Hibernate 가 모든 컬럼을 덮어써 초기화가 사라진다. 쓰기 직전에 잠그고 읽으면 둘 중 하나가 끝난 뒤에 다른 쪽이 돈다.
     */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT r FROM RatingV3 r WHERE r.member.id = :memberV3Id")
    Optional<RatingV3> findForUpdateByMemberId(Long memberV3Id);

    /**
     * 06:00 일일 초기화. 일일 점수를 0 으로 되돌리고 스트릭을 하루 넘긴다.
     *
     * <p><b>이 쿼리가 스트릭 하루 넘김의 정본이다.</b> 규칙은 다음 네 가지다.
     *
     * <ul>
     *   <li>어제 풀었으면({@code streakData} 첫 글자가 {@code '1'}) 현재 스트릭과 시작일을 <b>유지</b>한다.
     *   <li>어제 풀지 않았으면 현재 스트릭을 {@code 0} 으로, 시작일을 오늘로 되돌린다.
     *   <li>{@code streakData} 를 오른쪽으로 한 칸 민다. 맨 앞에 {@code '0'} 을 붙이고 뒤 한 글자를 버려 365 자를 유지한다.
     *   <li>기준일을 오늘로 갱신한다.
     * </ul>
     *
     * <p>엔티티를 순회하지 않고 벌크로 처리한다. 전 회원 대상이라 영속성 컨텍스트에 올릴 이유가 없다. {@code clearAutomatically} 로 1차
     * 캐시를 비워, 갱신 전 값을 들고 있는 엔티티가 남지 않게 한다.
     */
    @Modifying(clearAutomatically = true)
    @Query("""
            UPDATE RatingV3 r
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
