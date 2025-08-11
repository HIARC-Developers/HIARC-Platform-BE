package com.hiarc.hiarc.domain.semester.domain;

import static com.hiarc.hiarc.domain.common.status.ApplicationStatus.*;

import com.hiarc.hiarc.domain.common.role.AdminRole;
import com.hiarc.hiarc.domain.common.role.MemberRole;
import com.hiarc.hiarc.domain.common.status.ApplicationStatus;
import com.hiarc.hiarc.domain.member.domain.Member;
import jakarta.persistence.*;
import java.time.LocalDate;
import lombok.AccessLevel;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;

@Getter
@Entity
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class SemesterMember {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "semester_member_id")
    private Long id;

    @Enumerated(EnumType.STRING)
    private ApplicationStatus applicationStatus;

    @Enumerated(EnumType.STRING)
    private MemberRole memberRole;

    @Enumerated(EnumType.STRING)
    private AdminRole adminRole;

    private LocalDate adminStartedAt;

    @ManyToOne(fetch = FetchType.LAZY, cascade = CascadeType.PERSIST)
    @JoinColumn(name = "member_id")
    private Member member;

    @ManyToOne(fetch = FetchType.LAZY, cascade = CascadeType.PERSIST)
    @JoinColumn(name = "semester_id")
    private Semester semester;

    @Builder(access = AccessLevel.PRIVATE)
    private SemesterMember(
            ApplicationStatus applicationStatus,
            MemberRole memberRole,
            AdminRole adminRole,
            LocalDate adminStartedAt,
            Member member,
            Semester semester) {
        this.applicationStatus = applicationStatus;
        this.memberRole = memberRole;
        this.adminRole = adminRole;
        this.adminStartedAt = adminStartedAt;
        this.member = member;
        this.semester = semester;
    }

    public static SemesterMember createPendingSemesterMember(Semester semester, Member member) {
        return SemesterMember.builder()
                .applicationStatus(PENDING_APPROVAL)
                .memberRole(member.getMemberRole())
                .adminRole(member.getAdminRole())
                .adminStartedAt(member.getAdminRole() != AdminRole.NONE ? LocalDate.now() : null)
                .member(member)
                .semester(semester)
                .build();
    }

    public static SemesterMember createApprovedSemesterMember(Semester semester, Member member) {
        return SemesterMember.builder()
                .applicationStatus(APPROVED)
                .memberRole(member.getMemberRole())
                .adminRole(member.getAdminRole())
                .adminStartedAt(member.getAdminRole() != AdminRole.NONE ? LocalDate.now() : null)
                .member(member)
                .semester(semester)
                .build();
    }

    public void updateApplicationStatus(ApplicationStatus applicationStatus) {
        this.applicationStatus = applicationStatus;
        if (this.applicationStatus == PENDING_APPROVAL || this.applicationStatus == REJECTED) {
            this.member.updateMemberRole(MemberRole.ASSOCIATE);
        } else if (this.applicationStatus == APPROVED) {
            this.member.updateMemberRole(MemberRole.REGULAR);
        }
    }

    public void updateAdminRole(AdminRole adminRole) {
        this.adminRole = adminRole;
        this.adminStartedAt = adminRole != AdminRole.NONE ? LocalDate.now() : null;
    }

    public void updateMemberRole(MemberRole memberRole) {
        this.memberRole = memberRole;
    }

    public static SemesterMember createAdminSemesterMember(
            Semester semester, Member member, MemberRole memberRole, AdminRole adminRole, LocalDate adminStartedAt) {
        return SemesterMember.builder()
                .applicationStatus(APPROVED)
                .memberRole(memberRole)
                .adminRole(adminRole)
                .adminStartedAt(adminStartedAt)
                .member(member)
                .semester(semester)
                .build();
    }
}
