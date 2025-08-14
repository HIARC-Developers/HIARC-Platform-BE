package com.hiarc.hiarc.domain.announcement.dao;

import com.hiarc.hiarc.domain.announcement.domain.Announcement;
import com.hiarc.hiarc.domain.announcement.domain.AnnouncementType;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface AnnouncementRepository extends JpaRepository<Announcement, Long>, AnnouncementRepositoryCustom {

    List<Announcement> findByScheduleStartAtBetweenAndIsPublicTrue(
            LocalDateTime startDateTime, LocalDateTime endDateTime);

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

    @Query(
            """
            SELECT a FROM Announcement a
            WHERE a.study.id = :studyId
            AND a.announcementType = :announcementType
            ORDER BY a.createdAt DESC
            """)
    List<Announcement> findByStudyIdAndAnnouncementTypeOrderByCreatedAtDesc(
            @Param("studyId") Long studyId, @Param("announcementType") AnnouncementType announcementType);

    @Query(
            """
            SELECT a FROM Announcement a
            WHERE a.study.id = :studyId
            AND a.announcementType = :announcementType
            AND a.isPublic = true
            ORDER BY a.createdAt DESC
            """)
    List<Announcement> findByStudyIdAndAnnouncementTypeAndIsPublicTrueOrderByCreatedAtDesc(
            @Param("studyId") Long studyId, @Param("announcementType") AnnouncementType announcementType);

    @Query(
            """
            SELECT a FROM Announcement a
            WHERE a.study.id = :studyId
            AND a.announcementType = :announcementType
            AND a.createdAt < :createdAt
            ORDER BY a.createdAt DESC
            """)
    List<Announcement> findPreviousAnnouncements(
            @Param("studyId") Long studyId,
            @Param("announcementType") AnnouncementType announcementType,
            @Param("createdAt") LocalDateTime createdAt);

    @Query(
            """
            SELECT a FROM Announcement a
            WHERE a.study.id = :studyId
            AND a.announcementType = :announcementType
            AND a.createdAt > :createdAt
            ORDER BY a.createdAt ASC
            """)
    List<Announcement> findNextAnnouncements(
            @Param("studyId") Long studyId,
            @Param("announcementType") AnnouncementType announcementType,
            @Param("createdAt") LocalDateTime createdAt);

    @Query(
            """
            SELECT a FROM Announcement a
            WHERE a.study.id = :studyId
            AND a.lecture.round = :round
            AND a.announcementType = :announcementType
            """)
    Announcement findByStudyIdAndLectureRoundAndAnnouncementType(
            @Param("studyId") Long studyId,
            @Param("round") Integer round,
            @Param("announcementType") AnnouncementType announcementType);
}
