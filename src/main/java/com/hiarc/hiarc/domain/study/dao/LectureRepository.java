package com.hiarc.hiarc.domain.study.dao;

import com.hiarc.hiarc.domain.study.domain.Assignment;
import com.hiarc.hiarc.domain.study.domain.Lecture;
import com.hiarc.hiarc.domain.study.domain.Study;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface LectureRepository extends JpaRepository<Lecture, Long> {

    Optional<Lecture> findByRound(Integer round);

    Optional<Lecture> findByStudyAndRound(Study study, Integer round);

    List<Lecture> findAllByStudy(Study study);

    // Assignment 관련 메서드들
    @Query("SELECT l.assignment FROM Lecture l WHERE l.study = :study AND l.round = :round")
    Optional<Assignment> findAssignmentByStudyAndRound(@Param("study") Study study, @Param("round") int round);

    @Query("SELECT l.assignment FROM Lecture l WHERE l.study = :study AND l.assignment IS NOT NULL")
    List<Assignment> findAssignmentsByStudy(@Param("study") Study study);
}
