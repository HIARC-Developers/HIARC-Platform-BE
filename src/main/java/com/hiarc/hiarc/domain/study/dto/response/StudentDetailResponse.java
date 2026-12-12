package com.hiarc.hiarc.domain.study.dto.response;

import com.hiarc.hiarc.domain.member.domain.MemberDisplay;
import com.hiarc.hiarc.domain.study.domain.Student;

public record StudentDetailResponse(
        Long id, String name, String handle, Integer attendanceCount, Integer assignmentCount) {

    public static StudentDetailResponse fromEntity(Student student) {
        MemberDisplay member = student.displayMember();
        return new StudentDetailResponse(
                member.memberId(),
                member.name(),
                member.handle(),
                student.getAttendance().getActiveCount(),
                student.getAssignment().getActiveCount());
    }
}
