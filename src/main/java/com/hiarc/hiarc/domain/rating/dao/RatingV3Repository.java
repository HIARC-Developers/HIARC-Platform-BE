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
     * 갱신 결과를 쓰기 직전의 행 잠금. 06:00 일일 초기화({@link #resetAllDailyScoreAndStreak})는 벌크 UPDATE 라,
     * 잠그지 않으면 초기화 전에 읽은 엔티티를 나중에 저장할 때 모든 컬럼을 덮어써 초기화가 사라짐
     */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT r FROM RatingV3 r WHERE r.member.id = :memberV3Id")
    Optional<RatingV3> findForUpdateByMemberId(Long memberV3Id);

    /**
     * 06:00 일일 초기화이자 스트릭 하루 넘김 규칙의 정본. 어제 풀었으면({@code streakData} 첫 글자가 {@code '1'})
     * 현재 스트릭과 시작일 유지, 아니면 0과 오늘로 초기화. {@code streakData} 는 365자를 유지하며 오른쪽으로 한 칸 이동,
     * 기준일은 오늘로 갱신. {@code clearAutomatically} 는 갱신 전 값을 든 1차 캐시 엔티티를 비우기 위한 설정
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
