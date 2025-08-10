package com.hiarc.hiarc.domain.study.dao;

import com.hiarc.hiarc.domain.study.domain.Assignment;
import com.hiarc.hiarc.domain.study.domain.Study;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface AssignmentRepository extends JpaRepository<Assignment, Long> {

    Optional<Assignment> findByStudyAndWeek(Study study, int week);

    List<Assignment> findByStudy(Study study);
}
