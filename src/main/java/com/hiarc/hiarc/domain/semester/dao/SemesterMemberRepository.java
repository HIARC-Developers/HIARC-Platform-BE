package com.hiarc.hiarc.domain.semester.dao;

import com.hiarc.hiarc.domain.common.role.MemberRole;
import com.hiarc.hiarc.domain.member.domain.Member;
import com.hiarc.hiarc.domain.semester.domain.Semester;
import com.hiarc.hiarc.domain.semester.domain.SemesterMember;
import java.util.List;
import java.util.Optional;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface SemesterMemberRepository extends JpaRepository<SemesterMember, Long>, SemesterMemberRepositoryCustom {
    List<SemesterMember> findBySemesterId(Long semesterId);

    Page<SemesterMember> findBySemester(Semester semester, Pageable pageable);

    Optional<SemesterMember> findBySemesterAndMember(Semester semester, Member member);

    // ADMIN 권한을 가진 SemesterMember 조회
    List<SemesterMember> findByMemberRole(MemberRole memberRole);

    // 특정 학기에서 ADMIN 권한을 가진 SemesterMember 조회
    List<SemesterMember> findBySemesterAndMemberRole(Semester semester, MemberRole memberRole);

    // 특정 학기에서 ADMIN 권한을 가진 Member ID 목록 조회
    @Query("SELECT sm.member.id FROM SemesterMember sm WHERE sm.semester = :semester AND sm.memberRole = :memberRole")
    List<Long> findMemberIdsBySemesterAndMemberRole(
            @Param("semester") Semester semester, @Param("memberRole") MemberRole memberRole);

    // 특정 학기에서 AdminRole != NONE인 SemesterMember 조회
    @Query("SELECT sm FROM SemesterMember sm WHERE sm.semester = :semester AND sm.adminRole != 'NONE'")
    List<SemesterMember> findBySemesterAndAdminRoleNotNone(@Param("semester") Semester semester);

    // 특정 학기에서 AdminRole == NONE인 SemesterMember 조회
    @Query("SELECT sm FROM SemesterMember sm WHERE sm.semester = :semester AND sm.adminRole = 'NONE'")
    List<SemesterMember> findBySemesterAndAdminRoleNone(@Param("semester") Semester semester);
}
