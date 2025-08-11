package com.hiarc.hiarc.domain.semester.dao;

import com.hiarc.hiarc.domain.member.domain.Member;
import com.hiarc.hiarc.domain.semester.domain.Semester;
import com.hiarc.hiarc.domain.semester.domain.SemesterMember;
import java.util.List;
import java.util.Optional;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

public interface SemesterMemberRepository extends JpaRepository<SemesterMember, Long>, SemesterMemberRepositoryCustom {
    List<SemesterMember> findBySemesterId(Long semesterId);

    Page<SemesterMember> findBySemester(Semester semester, Pageable pageable);

    Optional<SemesterMember> findBySemesterAndMember(Semester semester, Member member);
}
