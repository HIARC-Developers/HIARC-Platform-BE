package com.hiarc.hiarc.domain.study.dao;

import com.hiarc.hiarc.domain.member.domain.MemberV3;
import com.hiarc.hiarc.domain.study.domain.Assignment;
import com.hiarc.hiarc.domain.study.domain.Lecture;
import com.hiarc.hiarc.domain.study.domain.Study;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface LectureRepository extends JpaRepository<Lecture, Long> {

    Optional<Lecture> findByStudyAndRound(Study study, Integer round);

    Long countByStudy(Study study);

    Optional<Lecture> findByStudyIdAndRound(Long studyId, Integer round);

    List<Lecture> findAllByStudy(Study study);

    @Query("SELECT l.assignment FROM Lecture l WHERE l.study = :study AND l.round = :round")
    Optional<Assignment> findAssignmentByStudyAndRound(@Param("study") Study study, @Param("round") int round);

    @Query("SELECT l.assignment FROM Lecture l WHERE l.study = :study AND l.assignment IS NOT NULL")
    List<Assignment> findAssignmentsByStudy(@Param("study") Study study);

    // 회원이 수강하는 스터디의 강의 중 출석 마감 시각이 지나지 않은 강의 조회
    @Query("SELECT l FROM Lecture l "
            + "JOIN FETCH l.study s "
            + "JOIN FETCH s.students st "
            + "WHERE st.member = :member "
            + "AND :currentTime <= l.attendanceDeadline "
            + "AND l.isPublic = true "
            + "ORDER BY l.attendanceDeadline ASC")
    List<Lecture> findCurrentLecturesForAttendanceByMember(
            @Param("member") MemberV3 member, @Param("currentTime") LocalDateTime currentTime);

    @Query("SELECT COUNT(l) FROM Lecture l WHERE l.study.id = :studyId AND l.isPublic = true")
    int countByStudyId(@Param("studyId") Long studyId);

    List<Lecture> findByStudyIdOrderByRound(Long studyId);
}
