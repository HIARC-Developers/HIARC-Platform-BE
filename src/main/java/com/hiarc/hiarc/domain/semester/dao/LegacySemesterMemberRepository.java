package com.hiarc.hiarc.domain.semester.dao;

import com.hiarc.hiarc.domain.common.role.MemberRole;
import com.hiarc.hiarc.domain.common.status.ApplicationStatus;
import com.hiarc.hiarc.domain.semester.domain.LegacySemesterMember;
import com.hiarc.hiarc.domain.semester.domain.Semester;
import java.util.List;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.Repository;
import org.springframework.data.repository.query.Param;

/** 전환 전 학기 명단 읽기 전용 저장소. 저장 메서드를 두지 않으려고 {@link Repository} 를 상속한다. */
public interface LegacySemesterMemberRepository extends Repository<LegacySemesterMember, Long> {

    /**
     * 구 레이팅 배치의 대상 명단. 회원을 {@code JOIN FETCH} 로 함께 읽는다.
     *
     * <p>#196 에서 배치 스케줄을 멈췄으므로 운영 경로에서는 불리지 않는다. #197 이 배치를 걷어낼 때 함께 지운다.
     */
    @Query("""
            SELECT sm
            FROM LegacySemesterMember sm
            JOIN FETCH sm.member m
            WHERE sm.semester = :semester
                AND sm.applicationStatus = :applicationStatus
                AND m.memberRole IN :roles
            ORDER BY sm.id
            """)
    List<LegacySemesterMember> findAllWithMemberBySemesterAndRoles(
            @Param("semester") Semester semester,
            @Param("applicationStatus") ApplicationStatus applicationStatus,
            @Param("roles") List<MemberRole> roles);
}
