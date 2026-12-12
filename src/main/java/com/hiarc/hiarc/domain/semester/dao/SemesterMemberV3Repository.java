package com.hiarc.hiarc.domain.semester.dao;

import com.hiarc.hiarc.domain.common.status.ApplicationStatus;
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

    /** 학기의 승인 학회원. 레이팅이 시즌·이벤트를 열 때 학회원별 점수 행을 만드는 데 쓴다. */
    List<SemesterMemberV3> findBySemesterAndApplicationStatusOrderById(
            Semester semester, ApplicationStatus applicationStatus);

    /**
     * 학기의 승인 학회원을 회원과 함께 읽는다. 레이팅 갱신 큐가 주기마다 적재 대상을 고를 때 쓴다.
     *
     * <p>현재 학기에 승인된 학회원의 등급은 REGULAR·ADMIN 으로 파생되므로 등급 조건을 따로 걸지 않는다. 승인 직후 등급 파생이 커밋되기 전에도 대상에
     * 들어간다.
     */
    @Query("""
            SELECT sm
            FROM SemesterMemberV3 sm
            JOIN FETCH sm.member
            WHERE sm.semester = :semester AND sm.applicationStatus = :status
            ORDER BY sm.id
            """)
    List<SemesterMemberV3> findWithMemberBySemesterAndApplicationStatus(
            @Param("semester") Semester semester, @Param("status") ApplicationStatus status);

    // 특정 학기에서 AdminRole != NONE인 SemesterMemberV3 조회
    @Query("SELECT sm FROM SemesterMemberV3 sm WHERE sm.semester = :semester AND sm.adminRole != 'NONE'")
    List<SemesterMemberV3> findBySemesterAndAdminRoleNotNone(@Param("semester") Semester semester);

    // 특정 학기에서 AdminRole == NONE인 SemesterMemberV3 조회
    @Query("SELECT sm FROM SemesterMemberV3 sm WHERE sm.semester = :semester AND sm.adminRole = 'NONE'")
    List<SemesterMemberV3> findBySemesterAndAdminRoleNone(@Param("semester") Semester semester);

    List<SemesterMemberV3> findByMember(MemberV3 member);

    List<SemesterMemberV3> findByMemberAndHasApprovedNotificationTrue(MemberV3 member);
}
