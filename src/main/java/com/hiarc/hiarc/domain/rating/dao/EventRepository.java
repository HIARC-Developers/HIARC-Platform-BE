package com.hiarc.hiarc.domain.rating.dao;

import com.hiarc.hiarc.domain.rating.domain.Event;
import com.hiarc.hiarc.domain.rating.domain.Season;
import com.hiarc.hiarc.domain.semester.domain.Semester;
import java.time.LocalDateTime;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface EventRepository extends JpaRepository<Event, Long> {

    @Query("""
            SELECT
                CASE
                    WHEN COUNT(e) > 0
                        THEN true
                        ELSE false
                END
            FROM Event e
            WHERE e.season = :season
                AND e.dateTimeRange.startDateTime <= :end
                AND e.dateTimeRange.endDateTime >= :start
            """)
    boolean existsOverlap(
            @Param("start") LocalDateTime start, @Param("end") LocalDateTime end, @Param("season") Season season);

    @Query("""
            SELECT
                CASE
                    WHEN COUNT(e) > 0
                        THEN true
                        ELSE false
                END
            FROM Event e
            WHERE e.season = :season
                AND e.dateTimeRange.startDateTime <= :end
                AND e.dateTimeRange.endDateTime >= :start
                AND e != :self
            """)
    boolean existsOverlapExcludeSelf(
            @Param("start") LocalDateTime start,
            @Param("end") LocalDateTime end,
            @Param("season") Season season,
            @Param("self") Event self);

    /** 시즌 기간 축소 검증용 — 주어진 범위를 벗어나는 소속 이벤트가 있는지 확인한다. */
    @Query("""
            SELECT
                CASE
                    WHEN COUNT(e) > 0
                        THEN true
                        ELSE false
                END
            FROM Event e
            WHERE e.season = :season
                AND (e.dateTimeRange.startDateTime < :start
                    OR e.dateTimeRange.endDateTime > :end)
            """)
    boolean existsOutsideRange(
            @Param("start") LocalDateTime start, @Param("end") LocalDateTime end, @Param("season") Season season);

    List<Event> findBySeason(Season season);

    @Query("""
            SELECT e
            FROM Event e
            WHERE (:season IS NULL OR e.season = :season)
            ORDER BY e.dateTimeRange.startDateTime ASC
            """)
    List<Event> findAllBySeason(@Param("season") Season season);

    @Query("""
            SELECT e
            FROM Event e
            JOIN e.season s
            WHERE (:semester IS NULL OR s.semester = :semester)
            ORDER BY e.dateTimeRange.startDateTime ASC
            """)
    List<Event> findAllBySemester(@Param("semester") Semester semester);

    @Query("""
            SELECT e
            FROM Event e
            WHERE (e.dateTimeRange.startDateTime BETWEEN :start AND :end)
                OR (e.dateTimeRange.endDateTime BETWEEN :start AND :end)
            """)
    List<Event> findAllEventBetween(@Param("start") LocalDateTime start, @Param("end") LocalDateTime end);
}
