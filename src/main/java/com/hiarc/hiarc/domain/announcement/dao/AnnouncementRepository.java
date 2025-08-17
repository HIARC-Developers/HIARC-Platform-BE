package com.hiarc.hiarc.domain.announcement.dao;

import com.hiarc.hiarc.domain.announcement.domain.Announcement;
import com.hiarc.hiarc.domain.announcement.domain.AnnouncementType;
import java.time.LocalDateTime;
import java.util.List;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface AnnouncementRepository extends JpaRepository<Announcement, Long>, AnnouncementRepositoryCustom {

    // scheduleStartAt 있으면 무조건 그거 기준으로 정렬.
    @Query(
            """
            SELECT a FROM Announcement a
            WHERE (
                    (a.scheduleStartAt BETWEEN :startDateTime AND :endDateTime)
                 OR (a.scheduleStartAt IS NULL AND a.createdAt BETWEEN :startDateTime AND :endDateTime)
                  )
              AND a.isPublic = true
            ORDER BY COALESCE(a.scheduleStartAt, a.createdAt)
            """)
    List<Announcement> findPublicScheduleByDateTimeBetween(
            @Param("startDateTime") LocalDateTime startDateTime, @Param("endDateTime") LocalDateTime endDateTime);

    @Query(
            """
            SELECT a
            FROM Announcement a
            WHERE a.scheduleStartAt > :currentTime
            AND a.isPublic = true
            AND a.announcementType != :announcementType
            ORDER BY a.scheduleStartAt DESC
            """)
    List<Announcement> findPublicScheduleAtFutureExclude(
            @Param("currentTime") LocalDateTime currentTime,
            @Param("announcementType") AnnouncementType announcementType,
            Pageable pageable);

    @Query(
            """
            SELECT a
            FROM Announcement a
            WHERE COALESCE(a.scheduleStartAt, a.createdAt) <= :currentTime
            AND a.isPublic = true
            AND a.announcementType != :announcementType
            ORDER BY COALESCE(a.scheduleStartAt, a.createdAt) DESC
            """)
    List<Announcement> findPublicScheduleAtPastExclude(
            @Param("currentTime") LocalDateTime currentTime,
            @Param("announcementType") AnnouncementType announcementType,
            Pageable pageable);

    @Query(
            """
            SELECT a
            FROM Announcement a
            WHERE a.scheduleStartAt > :currentTime
            AND a.isPublic = true
            AND a.announcementType = :announcementType
            ORDER BY a.scheduleStartAt DESC
            """)
    List<Announcement> findPublicScheduleAtFutureInclude(
            @Param("currentTime") LocalDateTime currentTime,
            @Param("announcementType") AnnouncementType announcementType,
            Pageable pageable);

    @Query(
            """
            SELECT a
            FROM Announcement a
            WHERE COALESCE(a.scheduleStartAt, a.createdAt) <= :currentTime
            AND a.isPublic = true
            AND a.announcementType = :announcementType
            ORDER BY COALESCE(a.scheduleStartAt, a.createdAt) DESC
            """)
    List<Announcement> findPublicScheduleAtPastInclude(
            @Param("currentTime") LocalDateTime currentTime,
            @Param("announcementType") AnnouncementType announcementType,
            Pageable pageable);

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
