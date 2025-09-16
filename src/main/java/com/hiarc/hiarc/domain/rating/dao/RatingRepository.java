package com.hiarc.hiarc.domain.rating.dao;

import com.hiarc.hiarc.domain.rating.domain.Rating;
import java.time.LocalDate;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;

public interface RatingRepository extends JpaRepository<Rating, Long>, RatingRepositoryCustom {

    @Modifying(clearAutomatically = true)
    @Query(
            """
            UPDATE Rating r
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
