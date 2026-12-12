package com.hiarc.hiarc.domain.semester.domain;

import com.hiarc.hiarc.domain.common.role.AdminRole;
import com.hiarc.hiarc.domain.common.status.ApplicationStatus;
import com.hiarc.hiarc.domain.member.domain.LegacyMember;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;
import org.hibernate.annotations.Immutable;

/**
 * solved.ac 전환 전 학기 명단(구 {@code semester_member} 테이블). 구 레이팅 v2 랭킹에만 읽는다.
 *
 * <p>#196 이후 이 테이블에는 쓰지 않는다. {@code BaseEntity} 를 상속하지 않아 감사 컬럼({@code created_member_id} 등)은 매핑하지 않는다. 새 감사
 * 컬럼은 {@link SemesterMemberV3} 에만 있다.
 */
@Getter
@Entity
@Immutable
@Table(name = "semester_member")
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class LegacySemesterMember {

    @Id
    @Column(name = "semester_member_id")
    private Long id;

    /** 그 학기 시점의 LinearSolve 핸들 스냅샷. */
    @Column(name = "linear_solve_handle")
    private String handle;

    private String name;
    private String studentId;

    @Enumerated(EnumType.STRING)
    private ApplicationStatus applicationStatus;

    @Enumerated(EnumType.STRING)
    private AdminRole adminRole;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "member_id")
    private LegacyMember member;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "semester_id")
    private Semester semester;
}
