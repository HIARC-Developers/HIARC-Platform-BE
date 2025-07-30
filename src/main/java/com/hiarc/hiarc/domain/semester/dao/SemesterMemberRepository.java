package com.hiarc.hiarc.domain.semester.dao;

import com.hiarc.hiarc.domain.semester.domain.SemesterMember;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

public interface SemesterMemberRepository extends JpaRepository<SemesterMember, Long> {
    List<SemesterMember> findBySemesterId(Long semesterId);
}
