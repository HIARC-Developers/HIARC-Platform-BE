package com.hiarc.hiarc.domain.study.dto.response;

import com.hiarc.hiarc.domain.common.status.ActiveStatus;
import com.hiarc.hiarc.domain.semester.domain.SemesterType;
import com.hiarc.hiarc.domain.study.domain.Study;

public record AllStudyResponse(
        Long studyId,
        String studyName,
        Integer semesterYear,
        SemesterType semesterType,
        ActiveStatus studyStatus,
        Long instructorId,
        String instructorName,
        String instructorLinearSolveHandle) {

    public static AllStudyResponse from(Study study) {
        return new AllStudyResponse(
                study.getId(),
                study.getName(),
                study.getSemester().getSemesterYear(),
                study.getSemester().getSemesterType(),
                study.getStudyStatus(),
                study.getInstructor().getId(),
                study.getInstructor().getName(),
                study.getInstructor().getLinearSolveHandle());
    }
}
