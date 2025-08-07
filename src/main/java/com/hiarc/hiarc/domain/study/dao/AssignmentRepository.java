package com.hiarc.hiarc.domain.study.dao;

import com.hiarc.hiarc.domain.member.domain.Member;
import com.hiarc.hiarc.domain.study.domain.Assignment;
import com.hiarc.hiarc.domain.study.domain.Study;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface AssignmentRepository extends JpaRepository<Assignment, Long> {
    Optional<Assignment> findByMemberAndStudyAndWeek(Member member, Study study, Integer week);

    List<Assignment> findByMemberAndStudy(Member member, Study study);
}
