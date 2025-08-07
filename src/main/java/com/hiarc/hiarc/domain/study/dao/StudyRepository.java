package com.hiarc.hiarc.domain.study.dao;

import com.hiarc.hiarc.domain.common.status.ActiveStatus;
import com.hiarc.hiarc.domain.semester.domain.Semester;
import com.hiarc.hiarc.domain.study.domain.Study;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

public interface StudyRepository extends JpaRepository<Study, Long>, StudyRepositoryCustom {

    List<Study> findBySemesterAndStudyStatusIn(Semester semester, List<ActiveStatus> activeStatuses);
}
