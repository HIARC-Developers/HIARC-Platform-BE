package com.hiarc.hiarc.domain.study.dao;

import com.hiarc.hiarc.domain.member.domain.Member;
import com.hiarc.hiarc.domain.study.domain.Attendance;
import com.hiarc.hiarc.domain.study.domain.Study;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface AttendanceRepository extends JpaRepository<Attendance, Long> {
    Optional<Attendance> findByMemberAndStudyAndWeek(Member member, Study study, Integer week);

    List<Attendance> findByMemberAndStudy(Member member, Study study);
}
