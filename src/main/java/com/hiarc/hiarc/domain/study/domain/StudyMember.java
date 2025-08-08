package com.hiarc.hiarc.domain.study.domain;

import com.hiarc.hiarc.domain.common.status.ApplicationStatus;
import com.hiarc.hiarc.domain.member.domain.Member;
import com.hiarc.hiarc.domain.study.domain.vo.Assignment;
import com.hiarc.hiarc.domain.study.domain.vo.Attendance;
import com.hiarc.hiarc.global.common.apiPayload.code.status.ErrorStatus;
import com.hiarc.hiarc.global.common.exception.GeneralException;
import jakarta.persistence.*;
import lombok.*;

@Getter
@Entity
@Builder
@AllArgsConstructor
@NoArgsConstructor
public class StudyMember {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "study_member_id")
    private Long id;

    @Enumerated(EnumType.STRING)
    private ApplicationStatus applicationStatus;

    // Todo: StudyRole 삭제. StudyMember -> Student로 변경
    // instructor을 Study에 따로 할당했음.
    @Enumerated(EnumType.STRING)
    private StudyRole studyRole;

    @Embedded
    private Attendance attendance;

    @Embedded
    private Assignment assignment;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "member_id")
    private Member member;

    @Setter
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "study_id")
    private Study study;

    public void checkAttendance(Integer week, Boolean isPresent) {
        if (this.studyRole != StudyRole.STUDENT) {
            throw new GeneralException(ErrorStatus.INSTRUCTOR_CANNOT_ATTEND);
        }
        this.attendance = this.attendance.updateStatus(week, isPresent);
    }

    @Builder(access = AccessLevel.PRIVATE)
    private StudyMember(
            ApplicationStatus applicationStatus,
            StudyRole studyRole,
            Attendance attendance,
            Assignment assignment,
            Member member,
            Study study) {}

    public static StudyMember createStudyMember(Member member, Study study) {
        return StudyMember.builder()
                .applicationStatus(ApplicationStatus.PENDING_APPROVAL)
                .studyRole(StudyRole.STUDENT)
                .attendance(Attendance.create())
                .assignment(Assignment.create())
                .member(member)
                .study(study)
                .build();
    }
}
