package com.hiarc.hiarc.domain.study.dto.response;

import com.hiarc.hiarc.domain.study.domain.Student;
import java.util.List;

public record StudentStatusSimpleResponse(
        Long memberId,
        String memberName,
        String bojHandle,
        List<Boolean> attendances,
        Integer attendanceCount,
        List<Boolean> assignments,
        Integer assignmentCount,
        Integer totalRounds) {

    public static StudentStatusSimpleResponse from(Student student, int totalRound) {
        return new StudentStatusSimpleResponse(
                student.getMember().getId(),
                student.getMember().getName(),
                student.getMember().getBojHandle(),
                student.getAttendance().getStatusAsList(totalRound),
                student.getAttendance().getActiveCount(),
                student.getAssignment().getStatusAsList(totalRound),
                student.getAssignment().getActiveCount(),
                totalRound);
    }
}
