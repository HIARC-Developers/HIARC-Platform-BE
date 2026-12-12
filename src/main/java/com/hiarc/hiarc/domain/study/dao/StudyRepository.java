package com.hiarc.hiarc.domain.study.dao;

import com.hiarc.hiarc.domain.member.domain.MemberV3;
import com.hiarc.hiarc.domain.semester.domain.Semester;
import com.hiarc.hiarc.domain.study.domain.Study;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface StudyRepository extends JpaRepository<Study, Long>, StudyRepositoryCustom {

    List<Study> findAllByInstructor(MemberV3 member);

    List<Study> findBySemester(Semester semester);

    List<Study> findByInstructorId(Long instructorId);

    Optional<Study> findByIdAndInstructorId(Long studyId, Long instructorId);
}
