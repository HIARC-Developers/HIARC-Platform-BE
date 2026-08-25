package com.hiarc.hiarc.domain.study.dto.response;

import com.hiarc.hiarc.domain.study.domain.Student;
import java.util.List;

public record StudentStatusSimpleResponse(
        Long memberId,
        String memberName,
        String linearSolveHandle,
        Integer attendanceCount,
        Integer assignmentCount,
        List<RoundStatusDto> roundStatuses,
        Integer totalRounds) {

    public static StudentStatusSimpleResponse of(
            Student student, Integer totalRounds, List<RoundStatusDto> roundStatuses) {
        return new StudentStatusSimpleResponse(
                student.getMember().getId(),
                student.getMember().getName(),
                student.getMember().getLinearSolveHandle(),
                student.getAttendance().getActiveCount(),
                student.getAssignment().getActiveCount(),
                roundStatuses,
                totalRounds);
    }
}
