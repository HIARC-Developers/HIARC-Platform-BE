package com.hiarc.hiarc.domain.semester.dao;

import com.hiarc.hiarc.domain.member.domain.MemberV3;
import com.hiarc.hiarc.domain.semester.domain.Semester;
import com.hiarc.hiarc.domain.semester.domain.SemesterMemberV3;
import java.util.List;
import java.util.Optional;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface SemesterMemberV3Repository
        extends JpaRepository<SemesterMemberV3, Long>, SemesterMemberV3RepositoryCustom {
    List<SemesterMemberV3> findBySemesterId(Long semesterId);

    List<SemesterMemberV3> findBySemesterOrderById(Semester semester);

    Page<SemesterMemberV3> findBySemesterOrderById(Semester semester, Pageable pageable);

    Optional<SemesterMemberV3> findBySemesterAndMember(Semester semester, MemberV3 member);

    // 특정 학기에서 AdminRole != NONE인 SemesterMemberV3 조회
    @Query("SELECT sm FROM SemesterMemberV3 sm WHERE sm.semester = :semester AND sm.adminRole != 'NONE'")
    List<SemesterMemberV3> findBySemesterAndAdminRoleNotNone(@Param("semester") Semester semester);

    // 특정 학기에서 AdminRole == NONE인 SemesterMemberV3 조회
    @Query("SELECT sm FROM SemesterMemberV3 sm WHERE sm.semester = :semester AND sm.adminRole = 'NONE'")
    List<SemesterMemberV3> findBySemesterAndAdminRoleNone(@Param("semester") Semester semester);

    List<SemesterMemberV3> findByMember(MemberV3 member);

    List<SemesterMemberV3> findByMemberAndHasApprovedNotificationTrue(MemberV3 member);
}
