package com.hiarc.hiarc.domain.recruitment.dto.response;

import com.hiarc.hiarc.domain.common.status.ApplicationStatus;
import com.hiarc.hiarc.domain.member.domain.AbsenceStatus;
import com.hiarc.hiarc.domain.member.domain.Grade;
import com.hiarc.hiarc.domain.semester.domain.SemesterMember;

public record RecruitingMemberResponse(
        Long memberId,
        String memberName,
        String linearSolveHandle,
        String phoneAddress,
        String studentId,
        String department,
        Boolean isDoubleMajor,
        Grade grade,
        AbsenceStatus absenceStatus,
        ApplicationStatus applicationStatus) {

    public static RecruitingMemberResponse from(SemesterMember semesterMember) {
        return new RecruitingMemberResponse(
                semesterMember.getMember().getId(),
                semesterMember.getMember().getName(),
                semesterMember.getMember().getLinearSolveHandle(),
                semesterMember.getMember().getPhoneAddress(),
                semesterMember.getMember().getStudentId(),
                semesterMember.getMember().getDepartment(),
                semesterMember.getMember().getIsDoubleMajor(),
                semesterMember.getMember().getGrade(),
                semesterMember.getMember().getAbsenceStatus(),
                semesterMember.getApplicationStatus());
    }
}
