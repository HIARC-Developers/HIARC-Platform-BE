package com.hiarc.hiarc.domain.semester.dao;

import com.hiarc.hiarc.domain.common.role.MemberRole;
import com.hiarc.hiarc.domain.common.status.ApplicationStatus;
import com.hiarc.hiarc.domain.member.domain.Member;
import com.hiarc.hiarc.domain.rating.domain.Division;
import com.hiarc.hiarc.domain.rating.domain.Rating;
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

    List<SemesterMember> findBySemesterOrderById(Semester semester);

    @Query("""
            SELECT m
            FROM SemesterMember sm
            JOIN sm.member m
            WHERE sm.semester = :semester
                AND sm.applicationStatus = :applicationStatus
                AND m.memberRole IN :roles
            """)
    List<Member> findAllMemberBySemesterOrderById(
            @Param("semester") Semester semester,
            @Param("applicationStatus") ApplicationStatus applicationStatus,
            @Param("roles") List<MemberRole> roles);

    List<SemesterMember> findBySemesterAndApplicationStatusOrderById(
            Semester semester, ApplicationStatus applicationStatus);

    /**
     * 레이팅 배치의 대상 명단. {@code findAllMemberBySemesterOrderById} 와 조건은 같지만 <b>{@link SemesterMember} 를
     * 돌려준다</b> — 점수 v2 가 {@code Rating} 이 아니라 이 엔티티를 참조하기 때문이다.
     *
     * <p>{@code JOIN FETCH} 로 회원을 함께 읽는다. 배치가 곧바로 {@code member.linearSolveHandle} 을 전원분 훑으므로 지연 로딩으로
     * 두면 N+1 이 된다.
     */
    @Query("""
            SELECT sm
            FROM SemesterMember sm
            JOIN FETCH sm.member m
            WHERE sm.semester = :semester
                AND sm.applicationStatus = :applicationStatus
                AND m.memberRole IN :roles
            ORDER BY sm.id
            """)
    List<SemesterMember> findAllWithMemberBySemesterAndRoles(
            @Param("semester") Semester semester,
            @Param("applicationStatus") ApplicationStatus applicationStatus,
            @Param("roles") List<MemberRole> roles);

    Page<SemesterMember> findBySemesterOrderById(Semester semester, Pageable pageable);

    Optional<SemesterMember> findBySemesterAndMember(Semester semester, Member member);

    // 특정 학기에서 AdminRole != NONE인 SemesterMember 조회
    @Query("SELECT sm FROM SemesterMember sm WHERE sm.semester = :semester AND sm.adminRole != 'NONE'")
    List<SemesterMember> findBySemesterAndAdminRoleNotNone(@Param("semester") Semester semester);

    // 특정 학기에서 AdminRole == NONE인 SemesterMember 조회
    @Query("SELECT sm FROM SemesterMember sm WHERE sm.semester = :semester AND sm.adminRole = 'NONE'")
    List<SemesterMember> findBySemesterAndAdminRoleNone(@Param("semester") Semester semester);

    List<SemesterMember> findByMember(Member member);

    @Query("""
            SELECT r
            FROM SemesterMember sm
            JOIN sm.member m
            JOIN m.rating r
            WHERE sm.semester = :semester
                AND sm.applicationStatus = :applicationStatus
            """)
    List<Rating> findRatingsBySemester(
            @Param("semester") Semester semester, @Param("applicationStatus") ApplicationStatus applicationStatus);

    @Query("""
            SELECT r
            FROM SemesterMember sm
            JOIN sm.member m
            JOIN m.rating r
            WHERE sm.semester = :semester
                AND sm.applicationStatus = :applicationStatus
                AND r.division = :division
            """)
    List<Rating> findRatingsBySemesterAndDivision(
            @Param("semester") Semester semester,
            @Param("division") Division division,
            @Param("applicationStatus") ApplicationStatus applicationStatus);
}
