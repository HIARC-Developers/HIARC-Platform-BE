package com.hiarc.hiarc.domain.announcement.dao;

import com.hiarc.hiarc.domain.announcement.domain.Announcement;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface AnnouncementRepository
        extends JpaRepository<Announcement, Long>, JpaSpecificationExecutor<Announcement> {

    List<Announcement> findByScheduledAtBetweenAndIsPublicTrue(LocalDateTime startDateTime, LocalDateTime endDateTime);

    @Query(
            """
    SELECT a
    FROM Announcement a
    WHERE a.applicationForm IS NOT NULL
      AND a.applicationForm.dateRange.startDate >= :startDate
      AND a.applicationForm.dateRange.endDate <= :endDate
      AND a.isPublic = true
    """)
    List<Announcement> findApplicationSchedule(
            @Param("startDate") LocalDate startDate, @Param("endDate") LocalDate endDate);
}
