package com.hiarc.hiarc.domain.study.domain;

import com.hiarc.hiarc.domain.common.status.ApplicationStatus;
import com.hiarc.hiarc.domain.member.domain.Member;
import com.hiarc.hiarc.domain.study.domain.vo.WeeklyStatus;
import jakarta.persistence.*;
import lombok.*;

@Getter
@Entity
@Builder
@AllArgsConstructor
@NoArgsConstructor
public class Student {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "study_member_id")
    private Long id;

    @Enumerated(EnumType.STRING)
    private ApplicationStatus applicationStatus;

    @Embedded
    @AttributeOverride(name = "data", column = @Column(name = "attendance_data"))
    private WeeklyStatus attendance;

    @Embedded
    @AttributeOverride(name = "data", column = @Column(name = "assignment_data"))
    private WeeklyStatus assignment;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "member_id")
    private Member member;

    @Setter
    @Getter
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "study_id")
    private Study study;

    public void checkAttendance(Integer round, Boolean isPresent) {
        updateAttendanceStatus(round, isPresent);
    }

    public void updateAttendanceStatus(Integer round, Boolean isPresent) {
        this.attendance = this.attendance.updateStatus(round, isPresent);
    }

    public void updateAssignmentStatus(Integer round, Boolean isCompleted) {
        this.assignment = this.assignment.updateStatus(round, isCompleted);
    }

    @Builder(access = AccessLevel.PRIVATE)
    private Student(
            ApplicationStatus applicationStatus,
            StudyRole studyRole,
            WeeklyStatus attendance,
            WeeklyStatus assignment,
            Member member,
            Study study) {}

    public static Student createStudent(Member member, Study study) {
        return Student.builder()
                .applicationStatus(ApplicationStatus.PENDING_APPROVAL)
                .attendance(WeeklyStatus.create())
                .assignment(WeeklyStatus.create())
                .member(member)
                .study(study)
                .build();
    }
}
