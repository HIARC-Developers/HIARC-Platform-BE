package com.hiarc.hiarc.domain.study.dto.response;

import com.hiarc.hiarc.domain.member.domain.MemberDisplay;
import com.hiarc.hiarc.domain.study.domain.Student;
import java.util.List;

public record StudentStatusSimpleResponse(
        Long memberId,
        String memberName,
        String handle,
        Integer attendanceCount,
        Integer assignmentCount,
        List<RoundStatusDto> roundStatuses,
        Integer totalRounds) {

    public static StudentStatusSimpleResponse of(
            Student student, Integer totalRounds, List<RoundStatusDto> roundStatuses) {
        MemberDisplay member = student.displayMember();
        return new StudentStatusSimpleResponse(
                member.memberId(),
                member.name(),
                member.handle(),
                student.getAttendance().getActiveCount(),
                student.getAssignment().getActiveCount(),
                roundStatuses,
                totalRounds);
    }
}
