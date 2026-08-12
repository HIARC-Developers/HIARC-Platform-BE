package com.hiarc.hiarc.domain.study.dto.response;

import com.hiarc.hiarc.domain.study.domain.Student;
import com.hiarc.hiarc.domain.study.domain.Study;
import java.util.List;

public record StudentStatusDetailResponse(
        String studyName,
        String memberName,
        String linearSolveHandle, // 유저 핸들(아이디)
        List<RoundStatusDto> roundStatuses,
        Integer totalRounds) {

    public static StudentStatusDetailResponse of(Study study, Student student, List<RoundStatusDto> roundStatuses) {
        return new StudentStatusDetailResponse(
                study.getName(),
                student.getMember().getName(),
                student.getMember().getLinearSolveHandle(),
                roundStatuses,
                roundStatuses.size());
    }
}
