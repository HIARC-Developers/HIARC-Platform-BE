package com.hiarc.hiarc.domain.study.dto.response;

import com.hiarc.hiarc.domain.common.status.ActiveStatus;
import com.hiarc.hiarc.domain.semester.domain.SemesterType;
import com.hiarc.hiarc.domain.study.domain.Difficulty;
import com.hiarc.hiarc.domain.study.domain.Study;

public record AllStudyResponse(
        Long studyId,
        String studyName,
        Integer semesterYear,
        SemesterType semesterType,
        ActiveStatus studyStatus,
        Difficulty difficulty,
        Long instructorId,
        String instructorName,
        String instructorBojHandle) {

    public static AllStudyResponse of(Study study, String instructor) {
        return new AllStudyResponse(
                study.getId(),
                study.getName(),
                study.getSemester().getSemesterYear(),
                study.getSemester().getSemesterType(),
                study.getStudyStatus(),
                study.getDifficulty(),
                study.getInstructor().getId(),
                study.getInstructor().getName(),
                study.getInstructor().getBojHandle());
    }
}
