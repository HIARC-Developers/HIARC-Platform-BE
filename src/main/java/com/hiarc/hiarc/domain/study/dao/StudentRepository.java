package com.hiarc.hiarc.domain.study.dao;

import com.hiarc.hiarc.domain.common.status.ApplicationStatus;
import com.hiarc.hiarc.domain.member.domain.Member;
import com.hiarc.hiarc.domain.semester.domain.Semester;
import com.hiarc.hiarc.domain.study.domain.Student;
import com.hiarc.hiarc.domain.study.domain.Study;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface StudentRepository extends JpaRepository<Student, Long>, StudentRepositoryCustom {

    // TODO: List<StudyMember>로 변경
    Optional<List<Student>> findByStudy(Study study);

    Optional<Student> findByStudyIdAndMemberId(Long studyId, Long memberId);

    List<Student> findAllByStudy(Study study);

    List<Student> findByMemberId(Long memberId);

    List<Student> findByMemberAndApplicationStatus(Member member, ApplicationStatus applicationStatus);

    Optional<Student> findByMemberAndStudy(Member member, Study study);

    boolean existsByStudyIdAndMemberId(Long studyId, Long memberId);

    List<Student> findByMemberIdAndApplicationStatus(Long memberId, ApplicationStatus applicationStatus);

    Optional<Student> findByMemberIdAndStudyId(Long memberId, Long studyId);

    @Query("SELECT s FROM Student s JOIN FETCH s.member "
            + "WHERE s.study.id = :studyId AND s.applicationStatus = :status "
            + "ORDER BY s.member.name")
    List<Student> findByStudyIdAndApplicationStatus(
            @Param("studyId") Long studyId, @Param("status") ApplicationStatus status);

    List<Student> findByMemberAndStudySemester(Member member, Semester semester);
}
