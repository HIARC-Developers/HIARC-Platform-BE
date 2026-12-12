package com.hiarc.hiarc.domain.study.dao;

import com.hiarc.hiarc.domain.member.domain.MemberV3;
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

    List<Student> findAllByStudyGroup(StudyGroup studyGroup);

    Optional<Student> findByStudyIdAndMemberId(Long studyId, Long memberId);

    List<Student> findAllByStudy(Study study);

    List<Student> findByMemberId(Long memberId);

    Optional<Student> findByMemberAndStudy(MemberV3 member, Study study);

    boolean existsByStudyIdAndMemberId(Long studyId, Long memberId);

    Optional<Student> findByMemberIdAndStudyId(Long memberId, Long studyId);

    /** 스터디 명단. 전환 전 수강생(구 회원만 있는 행)도 빠지지 않도록 두 회원 참조를 모두 LEFT JOIN 한다. */
    @Query("SELECT s FROM Student s "
            + "LEFT JOIN FETCH s.member m "
            + "LEFT JOIN FETCH s.legacyMember lm "
            + "WHERE s.study.id = :studyId "
            + "ORDER BY coalesce(m.name, lm.name), s.id")
    List<Student> findStudentsByStudyId(@Param("studyId") Long studyId);

    List<Student> findByMemberAndStudySemester(MemberV3 member, Semester semester);
}
