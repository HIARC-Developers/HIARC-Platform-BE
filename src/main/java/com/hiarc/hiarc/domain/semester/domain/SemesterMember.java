package com.hiarc.hiarc.domain.semester.domain;

import static com.hiarc.hiarc.domain.common.status.ApplicationStatus.*;

import com.hiarc.hiarc.domain.common.BaseEntity;
import com.hiarc.hiarc.domain.common.role.AdminRole;
import com.hiarc.hiarc.domain.common.status.ApplicationStatus;
import com.hiarc.hiarc.domain.member.domain.AbsenceStatus;
import com.hiarc.hiarc.domain.member.domain.Grade;
import com.hiarc.hiarc.domain.member.domain.Member;
import com.hiarc.hiarc.domain.semester.domain.event.SemesterMemberStatusChangedEvent;
import jakarta.persistence.*;
import java.time.LocalDate;
import lombok.AccessLevel;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;

@Getter
@Entity
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class SemesterMember extends BaseEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "semester_member_id")
    private Long id;

    private String linearSolveHandle;

    private String name;

    private String email;

    private String phoneAddress;

    private String studentId;

    @Enumerated(EnumType.STRING)
    private Grade grade;

    @Enumerated(EnumType.STRING)
    private ApplicationStatus applicationStatus;

    @Enumerated(EnumType.STRING)
    private AdminRole adminRole;

    private LocalDate adminStartedAt;

    private String department;

    private Boolean isDoubleMajor;

    @Enumerated(EnumType.STRING)
    private AbsenceStatus absenceStatus;

    private Boolean hasApprovedNotification;

    @ManyToOne(fetch = FetchType.LAZY, cascade = CascadeType.PERSIST)
    @JoinColumn(name = "member_id")
    private Member member;

    @ManyToOne(fetch = FetchType.LAZY, cascade = CascadeType.PERSIST)
    @JoinColumn(name = "semester_id")
    private Semester semester;

    @Builder(access = AccessLevel.PRIVATE)
    private SemesterMember(
            String linearSolveHandle,
            String name,
            String email,
            String phoneAddress,
            String studentId,
            Grade grade,
            ApplicationStatus applicationStatus,
            AdminRole adminRole,
            LocalDate adminStartedAt,
            String department,
            Boolean isDoubleMajor,
            AbsenceStatus absenceStatus,
            Boolean hasApprovedNotification,
            Member member,
            Semester semester) {
        this.linearSolveHandle = linearSolveHandle;
        this.name = name;
        this.email = email;
        this.phoneAddress = phoneAddress;
        this.studentId = studentId;
        this.grade = grade;
        this.applicationStatus = applicationStatus;
        this.adminRole = adminRole;
        this.adminStartedAt = adminStartedAt;
        this.department = department;
        this.isDoubleMajor = isDoubleMajor;
        this.absenceStatus = absenceStatus;
        this.hasApprovedNotification = hasApprovedNotification;
        this.member = member;
        this.semester = semester;
    }

    public static SemesterMember createPendingSemesterMember(Semester semester, Member member) {
        return SemesterMember.builder()
                .linearSolveHandle(member.getLinearSolveHandle())
                .name(member.getName())
                .email(member.getEmail())
                .phoneAddress(member.getPhoneAddress())
                .studentId(member.getStudentId())
                .grade(member.getGrade())
                .applicationStatus(PENDING_APPROVAL)
                .adminRole(AdminRole.NONE)
                .department(member.getDepartment())
                .isDoubleMajor(member.getIsDoubleMajor())
                .absenceStatus(member.getAbsenceStatus())
                .hasApprovedNotification(false)
                .member(member)
                .semester(semester)
                .build();
    }

    public static SemesterMember createApprovedSemesterMember(Semester semester, Member member) {
        return SemesterMember.builder()
                .linearSolveHandle(member.getLinearSolveHandle())
                .name(member.getName())
                .email(member.getEmail())
                .phoneAddress(member.getPhoneAddress())
                .studentId(member.getStudentId())
                .grade(member.getGrade())
                .applicationStatus(APPROVED)
                .adminRole(AdminRole.NONE)
                .department(member.getDepartment())
                .isDoubleMajor(member.getIsDoubleMajor())
                .absenceStatus(member.getAbsenceStatus())
                .hasApprovedNotification(true)
                .member(member)
                .semester(semester)
                .build();
    }

    /**
     * 가입 신청 상태를 변경하고 이벤트를 발행한다. 회원 등급 반영은 이벤트 핸들러가 전담한다(최종 일관성 — D2). 이벤트는 호출부의 명시적
     * {@code repository.save()} 시점에 발행된다 — dirty checking만으로는 발행되지 않음.
     */
    public void updateApplicationStatus(ApplicationStatus applicationStatus) {
        updateApplicationStatusOnly(applicationStatus);
        registerEvent(new SemesterMemberStatusChangedEvent(this.id, this.member.getId(), applicationStatus));
    }

    /** 가입 신청 상태만 변경한다 (이벤트 미발행 — 과거/미래 학기 등 등급 파생이 불필요한 경로 전용). */
    public void updateApplicationStatusOnly(ApplicationStatus applicationStatus) {
        this.applicationStatus = applicationStatus;
        if (this.applicationStatus == PENDING_APPROVAL || this.applicationStatus == REJECTED) {
            this.hasApprovedNotification = false;
        } else if (this.applicationStatus == APPROVED) {
            this.hasApprovedNotification = true;
        }
    }

    public void updateAdminRole(AdminRole adminRole) {
        this.adminRole = adminRole;
        this.adminStartedAt = adminRole != AdminRole.NONE ? LocalDate.now() : null;
    }

    public void readApprovedNotification() {
        LocalDate now = LocalDate.now();
        if (this.semester.getRecruitment() == null) {
            this.hasApprovedNotification = false;
            return;
        }
        LocalDate expireDate =
                this.semester.getRecruitment().getDateRange().getEndDate().plusDays(3);
        if (now.isAfter(expireDate)) {
            this.hasApprovedNotification = false;
        }
        // 모집 마감일 + 3일 이전일 경우, 알림 읽어도 삭제되지 않음.
    }

    public static SemesterMember createAdminSemesterMember(Semester semester, Member member, AdminRole adminRole) {
        return SemesterMember.builder()
                .linearSolveHandle(member.getLinearSolveHandle())
                .name(member.getName())
                .email(member.getEmail())
                .phoneAddress(member.getPhoneAddress())
                .studentId(member.getStudentId())
                .grade(member.getGrade())
                .applicationStatus(APPROVED)
                .adminRole(adminRole)
                .adminStartedAt(LocalDate.now())
                .department(member.getDepartment())
                .isDoubleMajor(member.getIsDoubleMajor())
                .absenceStatus(member.getAbsenceStatus())
                .hasApprovedNotification(true)
                .member(member)
                .semester(semester)
                .build();
    }
}
