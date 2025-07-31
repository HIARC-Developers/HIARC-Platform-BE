package com.hiarc.hiarc.domain.study.dao;

import com.hiarc.hiarc.domain.common.status.ActiveStatus;
import com.hiarc.hiarc.domain.semester.domain.Semester;
import com.hiarc.hiarc.domain.study.domain.Study;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

public interface StudyRepository extends JpaRepository<Study, Long> {
    @Query(
            "SELECT s FROM Study s LEFT JOIN FETCH s.studyMembers sm LEFT JOIN FETCH sm.member WHERE sm.studyRole = 'INSTRUCTOR'")
    List<Study> findAllWithInstructor();

    List<Study> findBySemesterAndActiveStatusIn(Semester semester, List<ActiveStatus> activeStatuses);
}
