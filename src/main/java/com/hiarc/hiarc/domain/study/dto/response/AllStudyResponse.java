package com.hiarc.hiarc.domain.study.dto.response;

import com.hiarc.hiarc.domain.common.status.ActiveStatus;
import com.hiarc.hiarc.domain.member.domain.MemberDisplay;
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
        String instructorHandle) {

    public static AllStudyResponse from(Study study) {
        MemberDisplay instructor = study.displayInstructor();
        return new AllStudyResponse(
                study.getId(),
                study.getName(),
                study.getSemester().getSemesterYear(),
                study.getSemester().getSemesterType(),
                study.getStudyStatus(),
                instructor.memberId(),
                instructor.name(),
                instructor.handle());
    }
}
