package com.hiarc.hiarc.domain.study.dto.response;

import com.hiarc.hiarc.domain.study.domain.Student;

public record StudentStatusSimpleResponse(
        Long memberId,
        String memberName,
        String bojHandle,
        Integer attendanceCount,
        Integer assignmentCount,
        Integer totalRounds) {

    public static StudentStatusSimpleResponse of(Student student, Integer totalRounds) {
        return new StudentStatusSimpleResponse(
                student.getMember().getId(),
                student.getMember().getName(),
                student.getMember().getBojHandle(),
                student.getAttendance().getActiveCount(),
                student.getAssignment().getActiveCount(),
                totalRounds);
    }
}
