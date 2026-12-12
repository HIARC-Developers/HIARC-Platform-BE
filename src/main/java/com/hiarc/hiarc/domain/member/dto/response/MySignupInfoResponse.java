package com.hiarc.hiarc.domain.member.dto.response;

import com.hiarc.hiarc.domain.member.domain.AbsenceStatus;
import com.hiarc.hiarc.domain.member.domain.Grade;
import com.hiarc.hiarc.domain.member.domain.MemberV3;

public record MySignupInfoResponse(
        String name,
        String phoneAddress,
        String studentId,
        String department,
        Boolean isDoubleMajor,
        Grade grade,
        AbsenceStatus absenceStatus,
        String handle) {

    public static MySignupInfoResponse from(MemberV3 member) {
        return new MySignupInfoResponse(
                member.getName(),
                member.getPhoneAddress(),
                member.getStudentId(),
                member.getDepartment(),
                member.getIsDoubleMajor(),
                member.getGrade(),
                member.getAbsenceStatus(),
                member.getHandle());
    }
}
