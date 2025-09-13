package com.hiarc.hiarc.domain.rating.dao;

import com.hiarc.hiarc.domain.rating.domain.Season;
import com.hiarc.hiarc.domain.semester.domain.Semester;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface SeasonRepository extends JpaRepository<Season, Long> {

    @Query(
            """
            SELECT
                CASE
                    WHEN COUNT(s) > 0
                        THEN true
                        ELSE false
                END
            FROM Season s
            WHERE s.semester = :semester
                AND s.dateTimeRange.startDateTime <= :end
                AND s.dateTimeRange.endDateTime >= :start
            """)
    boolean existsOverlap(
            @Param("start") LocalDateTime start, @Param("end") LocalDateTime end, @Param("semester") Semester semester);

    @Query(
            """
            SELECT
                CASE
                    WHEN COUNT(s) > 0
                        THEN true
                        ELSE false
                END
            FROM Season s
            WHERE s.semester = :semester
                AND s.dateTimeRange.startDateTime <= :end
                AND s.dateTimeRange.endDateTime >= :start
                AND s != :self
            """)
    boolean existsOverlapExcludeSelf(
            @Param("start") LocalDateTime start,
            @Param("end") LocalDateTime end,
            @Param("semester") Semester semester,
            @Param("self") Season self);

    @Query(
            """
            SELECT s
            FROM Season s
            WHERE (:semester IS NULL OR s.semester = :semester)
            ORDER BY s.dateTimeRange.startDateTime ASC
            """)
    List<Season> findAllBySemester(@Param("semester") Semester semester);

    @Query(
            """
            SELECT s
            FROM Season s
            WHERE (s.dateTimeRange.startDateTime BETWEEN :start AND :end)
                OR (s.dateTimeRange.endDateTime BETWEEN :start AND :end)
            """)
    List<Season> findAllSeasonBetween(@Param("start") LocalDate start, @Param("end") LocalDate end);
}
