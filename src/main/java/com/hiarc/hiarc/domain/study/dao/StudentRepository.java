package com.hiarc.hiarc.domain.study.dao;

import com.hiarc.hiarc.domain.member.domain.Member;
import com.hiarc.hiarc.domain.semester.domain.Semester;
import com.hiarc.hiarc.domain.study.domain.Student;
import com.hiarc.hiarc.domain.study.domain.Study;
import com.hiarc.hiarc.domain.study.domain.StudyGroup;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface StudentRepository extends JpaRepository<Student, Long>, StudentRepositoryCustom {

    List<Student> findByStudy(Study study);

    List<Student> findAllByStudyGroup(StudyGroup studyGroup);

    Optional<Student> findByStudyIdAndMemberId(Long studyId, Long memberId);

    List<Student> findAllByStudy(Study study);

    List<Student> findByMemberId(Long memberId);

    Optional<Student> findByMemberAndStudy(Member member, Study study);

    boolean existsByStudyIdAndMemberId(Long studyId, Long memberId);

    Optional<Student> findByMemberIdAndStudyId(Long memberId, Long studyId);

    @Query("SELECT s FROM Student s JOIN FETCH s.member " + "WHERE s.study.id = :studyId " + "ORDER BY s.member.name")
    List<Student> findStudentsByStudyId(@Param("studyId") Long studyId);

    List<Student> findByMemberAndStudySemester(Member member, Semester semester);
}
