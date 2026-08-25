package com.hiarc.hiarc.domain.announcement.dao;

import com.hiarc.hiarc.domain.announcement.domain.Announcement;
import com.hiarc.hiarc.domain.announcement.domain.AnnouncementType;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface AnnouncementRepository extends JpaRepository<Announcement, Long>, AnnouncementRepositoryCustom {

    // scheduleStartAt 있으면 무조건 그거 기준으로 정렬.
    @Query("""
            SELECT a FROM Announcement a
            LEFT JOIN a.study s
            WHERE (
                    (a.scheduleStartAt BETWEEN :startDateTime AND :endDateTime)
                    OR (a.scheduleStartAt IS NULL AND a.createdAt BETWEEN :startDateTime AND :endDateTime)
                  )
            AND a.isPublic = true
            AND (a.announcementType != 'STUDY' OR (a.announcementType = 'STUDY' AND s.isPublic = true))
            ORDER BY COALESCE(a.scheduleStartAt, a.createdAt)
            """)
    List<Announcement> findPublicScheduleByDateTimeBetween(
            @Param("startDateTime") LocalDateTime startDateTime, @Param("endDateTime") LocalDateTime endDateTime);

    @Query("""
            SELECT a FROM Announcement a
            LEFT JOIN a.study s
            WHERE a.createdAt < :createdAt
            AND a.isPublic = true
            AND (a.announcementType != 'STUDY' OR (a.announcementType = 'STUDY' AND s.isPublic = true))
            ORDER BY a.createdAt DESC
            """)
    List<Announcement> findPublicPrevious(LocalDateTime createdAt, Pageable pageable);

    @Query("""
            SELECT a FROM Announcement a
            LEFT JOIN a.study s
            WHERE a.createdAt > :createdAt
            AND a.isPublic = true
            AND (a.announcementType != 'STUDY' OR (a.announcementType = 'STUDY' AND s.isPublic = true))
            ORDER BY a.createdAt ASC
            """)
    List<Announcement> findPublicNext(LocalDateTime createdAt, Pageable pageable);

    /**
     * 스터디의 공개 스터디 공지 id 목록.
     *
     * <p>스터디가 LinearSolve 에 처음 프로비저닝되는 순간, 그전에 쓰인 공지들은 아직 동기화 대상 조건 ④(스터디가
     * 프로비저닝돼 있을 것)를 넘지 못한 상태로 남아 있다. 그 공지들을 찾아 다시 동기화시키기 위한 조회다.
     * 엔티티가 아니라 id 만 가져온다 — 리스너에 넘길 것은 id 뿐이고 본문까지 끌어올 이유가 없다.
     */
    @Query("SELECT a.id FROM Announcement a"
            + " WHERE a.study.id = :studyId AND a.announcementType = 'STUDY' AND a.isPublic = true"
            + " ORDER BY a.id")
    List<Long> findPublicStudyAnnouncementIds(@Param("studyId") Long studyId);

    Optional<Announcement> findFirstByCreatedAtBeforeOrderByCreatedAtDesc(LocalDateTime createdAt);

    Optional<Announcement> findFirstByCreatedAtAfterOrderByCreatedAtAsc(LocalDateTime createdAt);

    @Query("""
            SELECT a
            FROM Announcement a
            LEFT JOIN a.study s
            WHERE a.scheduleStartAt > :currentTime
            AND a.isPublic = true
            AND (a.announcementType != 'STUDY' OR (a.announcementType = 'STUDY' AND s.isPublic = true))
            AND a.announcementType != :announcementType
            ORDER BY a.scheduleStartAt ASC
            """)
    List<Announcement> findPublicScheduleAtFutureExclude(
            @Param("currentTime") LocalDateTime currentTime,
            @Param("announcementType") AnnouncementType announcementType,
            Pageable pageable);

    @Query("""
            SELECT a
            FROM Announcement a
            LEFT JOIN a.study s
            WHERE COALESCE(a.scheduleStartAt, a.createdAt) <= :currentTime
            AND a.isPublic = true
            AND (a.announcementType != 'STUDY' OR (a.announcementType = 'STUDY' AND s.isPublic = true))
            AND a.announcementType != :announcementType
            ORDER BY COALESCE(a.scheduleStartAt, a.createdAt) DESC
            """)
    List<Announcement> findPublicScheduleAtPastExclude(
            @Param("currentTime") LocalDateTime currentTime,
            @Param("announcementType") AnnouncementType announcementType,
            Pageable pageable);

    @Query("""
            SELECT a
            FROM Announcement a
            WHERE a.scheduleStartAt > :currentTime
            AND a.isPublic = true
            AND a.announcementType = :announcementType
            ORDER BY a.scheduleStartAt ASC
            """)
    List<Announcement> findPublicScheduleAtFutureInclude(
            @Param("currentTime") LocalDateTime currentTime,
            @Param("announcementType") AnnouncementType announcementType,
            Pageable pageable);

    @Query("""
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

    @Query("""
            SELECT a FROM Announcement a
            WHERE a.study.id = :studyId
            AND a.announcementType = :announcementType
            AND a.createdAt < :createdAt
            AND a.lecture IS NULL
            ORDER BY a.createdAt DESC
            """)
    List<Announcement> findPreviousStudyAnnouncements(
            @Param("studyId") Long studyId,
            @Param("announcementType") AnnouncementType announcementType,
            @Param("createdAt") LocalDateTime createdAt);

    @Query("""
            SELECT a FROM Announcement a
            WHERE a.study.id = :studyId
            AND a.announcementType = :announcementType
            AND a.createdAt < :createdAt
            AND a.isPublic = true
            AND a.lecture IS NULL
            ORDER BY a.createdAt DESC
            """)
    List<Announcement> findPreviousPublicStudyAnnouncements(
            @Param("studyId") Long studyId,
            @Param("announcementType") AnnouncementType announcementType,
            @Param("createdAt") LocalDateTime createdAt);

    @Query("""
            SELECT a FROM Announcement a
            WHERE a.study.id = :studyId
            AND a.announcementType = :announcementType
            AND a.createdAt > :createdAt
            AND a.lecture IS NULL
            ORDER BY a.createdAt ASC
            """)
    List<Announcement> findNextStudyAnnouncements(
            @Param("studyId") Long studyId,
            @Param("announcementType") AnnouncementType announcementType,
            @Param("createdAt") LocalDateTime createdAt);

    @Query("""
            SELECT a FROM Announcement a
            WHERE a.study.id = :studyId
            AND a.announcementType = :announcementType
            AND a.createdAt > :createdAt
            AND a.isPublic = true
            AND a.lecture IS NULL
            ORDER BY a.createdAt ASC
            """)
    List<Announcement> findNextPublicStudyAnnouncements(
            @Param("studyId") Long studyId,
            @Param("announcementType") AnnouncementType announcementType,
            @Param("createdAt") LocalDateTime createdAt);

    @Query("""
            SELECT a FROM Announcement a
            WHERE a.study.id = :studyId
            AND a.announcementType = :announcementType
            AND a.lecture IS NOT NULL
            AND a.lecture.round < :round
            ORDER BY a.lecture.round DESC
            """)
    List<Announcement> findPreviousLectureAnnouncements(
            @Param("studyId") Long studyId,
            @Param("announcementType") AnnouncementType announcementType,
            @Param("round") Integer round);

    @Query("""
            SELECT a FROM Announcement a
            WHERE a.study.id = :studyId
            AND a.announcementType = :announcementType
            AND a.isPublic = true
            AND a.lecture IS NOT NULL
            AND a.lecture.round < :round
            ORDER BY a.lecture.round DESC
            """)
    List<Announcement> findPreviousPublicLectureAnnouncements(
            @Param("studyId") Long studyId,
            @Param("announcementType") AnnouncementType announcementType,
            @Param("round") Integer round);

    @Query("""
            SELECT a FROM Announcement a
            WHERE a.study.id = :studyId
            AND a.announcementType = :announcementType
            AND a.lecture IS NOT NULL
            AND a.lecture.round > :round
            ORDER BY a.lecture.round ASC
            """)
    List<Announcement> findNextLectureAnnouncements(
            @Param("studyId") Long studyId,
            @Param("announcementType") AnnouncementType announcementType,
            @Param("round") Integer round);

    @Query("""
            SELECT a FROM Announcement a
            WHERE a.study.id = :studyId
            AND a.announcementType = :announcementType
            AND a.isPublic = true
            AND a.lecture IS NOT NULL
            AND a.lecture.round > :round
            ORDER BY a.lecture.round ASC
            """)
    List<Announcement> findNextPublicLectureAnnouncements(
            @Param("studyId") Long studyId,
            @Param("announcementType") AnnouncementType announcementType,
            @Param("round") Integer round);

    @Query("""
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
