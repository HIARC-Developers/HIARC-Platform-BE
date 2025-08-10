package com.hiarc.hiarc.domain.study.dto.response;

import com.hiarc.hiarc.domain.study.domain.Student;
import com.hiarc.hiarc.domain.study.domain.Study;
import java.util.List;

public record MyAssignmentStatusResponse(Integer totalRound, List<Boolean> attendance) {
    public static MyAssignmentStatusResponse of(Study study, Student student) {
        int totalRound = study.getTotalRound();

        return new MyAssignmentStatusResponse(
                totalRound, student.getAssignment().getStatusAsList(totalRound) // WeeklyStatus에서 리스트 가져오기
                );
    }
}
