package com.hiarc.hiarc.domain.study.domain;

import com.hiarc.hiarc.domain.member.domain.LegacyMember;
import com.hiarc.hiarc.domain.member.domain.MemberDisplay;
import com.hiarc.hiarc.domain.member.domain.MemberV3;
import com.hiarc.hiarc.domain.study.domain.vo.WeeklyStatus;
import jakarta.persistence.*;
import lombok.*;

@Getter
@Entity
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class Student {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "study_member_id")
    private Long id;

    @Embedded
    @AttributeOverride(name = "data", column = @Column(name = "attendance_data"))
    private WeeklyStatus attendance;

    @Embedded
    @AttributeOverride(name = "data", column = @Column(name = "assignment_data"))
    private WeeklyStatus assignment;

    /** 수강생. #196 이후 신청한 행만 채워진다. 전환 전 수강생은 {@code member_id}(구 회원)에 남아 있다. */
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "member_v3_id")
    private MemberV3 member;

    /** 전환 전 수강생(구 회원). 표시에만 쓰고 이 엔티티로는 쓰지 않는다. */
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "member_id", insertable = false, updatable = false)
    private LegacyMember legacyMember;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "study_id")
    private Study study;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "study_group_id")
    private StudyGroup studyGroup;

    /** 화면에 보여 줄 수강생. 새 회원이 없으면 전환 전 수강생을 쓰고, 그때 회원 번호는 비운다. */
    public MemberDisplay displayMember() {
        return MemberDisplay.of(member, legacyMember);
    }

    public void checkAttendance(Integer round, Boolean isPresent) {
        updateAttendanceStatus(round, isPresent);
    }

    public void updateAttendanceStatus(Integer round, Boolean isPresent) {
        this.attendance.updateStatus(round, isPresent);
    }

    public void updateAssignmentStatus(Integer round, Boolean isCompleted) {
        this.assignment.updateStatus(round, isCompleted);
    }

    public void updateStudentGroup(StudyGroup studyGroup) {
        this.studyGroup = studyGroup;
    }

    /** 소속 스터디를 배정/해제한다 — {@link Study#addMember}/{@link Study#removeMember}에서만 호출된다. */
    void assignTo(Study study) {
        this.study = study;
    }

    @Builder(access = AccessLevel.PRIVATE)
    private Student(
            WeeklyStatus attendance, WeeklyStatus assignment, MemberV3 member, Study study, StudyGroup studyGroup) {
        this.attendance = attendance;
        this.assignment = assignment;
        this.member = member;
        this.study = study;
        this.studyGroup = studyGroup;
    }

    public static Student createStudent(MemberV3 member, Study study) {
        return Student.builder()
                .attendance(WeeklyStatus.create())
                .assignment(WeeklyStatus.create())
                .member(member)
                .study(study)
                .studyGroup(null)
                .build();
    }
}
