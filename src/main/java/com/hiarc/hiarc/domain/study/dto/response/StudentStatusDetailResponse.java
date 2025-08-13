package com.hiarc.hiarc.domain.study.dto.response;

import com.hiarc.hiarc.domain.study.domain.Student;
import com.hiarc.hiarc.domain.study.domain.Study;
import java.util.List;
import java.util.stream.Collectors;
import java.util.stream.IntStream;

public record StudentStatusDetailResponse(
        String studyName,
        String memberName,
        String bojHandle, // 유저 핸들(아이디)
        List<RoundStatusDto> roundStatuses,
        Integer totalRounds) {

    public static StudentStatusDetailResponse from(Student student, Study study) {
        List<Boolean> attendanceStatus = student.getAttendance().getStatusAsList(study.getTotalRound());
        List<Boolean> assignmentStatus = student.getAssignment().getStatusAsList(study.getTotalRound());

        List<RoundStatusDto> roundStatuses = IntStream.range(1, study.getTotalRound() + 1)
                .mapToObj(round -> RoundStatusDto.of(
                        round,
                        round <= attendanceStatus.size() ? attendanceStatus.get(round - 1) : false,
                        round <= assignmentStatus.size() ? assignmentStatus.get(round - 1) : false))
                .collect(Collectors.toList());

        return new StudentStatusDetailResponse(
                study.getName(),
                student.getMember().getName(),
                student.getMember().getBojHandle(),
                roundStatuses,
                study.getTotalRound());
    }
}
