package com.hiarc.hiarc.domain.study.dto.response;

import com.hiarc.hiarc.domain.study.domain.StudyMember;
import java.util.List;

public record MyAssignmentStatusResponse(Integer totalRound, List<Boolean> attendance) {
    public static MyAssignmentStatusResponse of(StudyMember studyMember) {
        return null;
    }
}
