package com.hiarc.hiarc.domain.study.dto.response;

import com.hiarc.hiarc.domain.study.domain.Study;
import com.hiarc.hiarc.domain.study.domain.StudyMember;

public record PublicStudyResponse(
        Long studyId,
        String activeStatus,
        Integer semesterYear,
        String semesterType,
        String difficulty,
        String name,
        String instructorName,
        String instructorBojHandle) {
    public static PublicStudyResponse from(Study study, StudyMember instructor) {
        return new PublicStudyResponse(
                study.getId(),
                study.getStudyStatus().getValue(),
                study.getSemester().getSemesterYear(),
                study.getSemester().getSemesterType().getValue(),
                study.getDifficulty().getValue(),
                study.getName(),
                instructor.getMember().getName(),
                instructor.getMember().getBojHandle());
    }
}
