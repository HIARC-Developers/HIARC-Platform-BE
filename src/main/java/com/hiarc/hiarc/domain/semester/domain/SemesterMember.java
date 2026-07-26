package com.hiarc.hiarc.domain.semester.domain;

import static com.hiarc.hiarc.domain.common.status.ApplicationStatus.*;

import com.hiarc.hiarc.domain.common.BaseEntity;
import com.hiarc.hiarc.domain.common.role.AdminRole;
import com.hiarc.hiarc.domain.common.role.MemberRole;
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

    private String bojHandle;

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
            String bojHandle,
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
        this.bojHandle = bojHandle;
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
                .bojHandle(member.getBojHandle())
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
                .bojHandle(member.getBojHandle())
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

    public void updateApplicationStatusWithMemberRole(ApplicationStatus applicationStatus) {
        this.applicationStatus = applicationStatus;
        if (this.applicationStatus == PENDING_APPROVAL || this.applicationStatus == REJECTED) {
            this.member.updateMemberRole(MemberRole.ASSOCIATE);
            this.hasApprovedNotification = false;
        } else if (this.applicationStatus == APPROVED) {
            this.member.updateMemberRole(MemberRole.REGULAR);
            this.hasApprovedNotification = true;
        }
        // 이벤트는 호출부의 명시적 repository.save() 시점에 발행된다 — dirty checking만으로는 발행되지 않음.
        // M3-B1 공존 단계: 위 직접 변이와 핸들러가 같은 결과를 계산하며, M3-B2에서 직접 변이를 절단한다.
        registerEvent(new SemesterMemberStatusChangedEvent(this.id, this.member.getId(), applicationStatus));
    }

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
                .bojHandle(member.getBojHandle())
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
