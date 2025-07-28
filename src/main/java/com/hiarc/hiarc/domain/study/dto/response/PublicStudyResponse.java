package com.hiarc.hiarc.domain.study.dto.response;

import com.hiarc.hiarc.domain.member.domain.Member;
import com.hiarc.hiarc.domain.study.domain.Study;

public record PublicStudyResponse(
        Long studyId,
        String activeStatus,
        Integer semesterYear,
        String semesterType,
        String difficulty,
        String name,
        Long instructorId,
        String instructorName,
        String instructorBojHandle) {
    public static PublicStudyResponse from(Study study, Member instructor) {
        return new PublicStudyResponse(
                study.getId(),
                study.getStudyStatus().getValue(),
                study.getSemester().getSemesterYear(),
                study.getSemester().getSemesterType().getValue(),
                study.getDifficulty().getValue(),
                study.getName(),
                instructor.getId(),
                instructor.getName(),
                instructor.getBojHandle());
    }
}
