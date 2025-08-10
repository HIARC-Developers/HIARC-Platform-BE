package com.hiarc.hiarc.domain.study.dao;

import com.hiarc.hiarc.domain.common.status.ActiveStatus;
import com.hiarc.hiarc.domain.semester.domain.Semester;
import com.hiarc.hiarc.domain.study.domain.Study;
import com.hiarc.hiarc.domain.study.dto.response.AllStudyResponse;
import java.util.List;
import java.util.Optional;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

public interface StudyRepository extends JpaRepository<Study, Long>, StudyRepositoryCustom {

    List<Study> findBySemesterAndStudyStatusIn(Semester semester, List<ActiveStatus> activeStatuses);

    List<Study> findByInstructorId(Long instructorId);

    Optional<Study> findByIdAndInstructorId(Long studyId, Long instructorId);

    @Query(
            value =
                    "SELECT new com.hiarc.hiarc.domain.study.dto.response.AllStudyResponse(s.id, s.name, s.instructor.name) "
                            + "FROM Study s JOIN s.instructor",
            countQuery = "SELECT COUNT(s) FROM Study s")
    Page<AllStudyResponse> findAllWithInstructor(Pageable pageable);
}
