package com.hiarc.hiarc.domain.study.dto.response;

import com.hiarc.hiarc.domain.study.domain.Study;
import java.time.LocalDate;
import java.time.LocalTime;

public record StudyDetailResponse(
        Long studyId,
        String name,
        String introduction,
        LocalDate recruitmentStartDate,
        LocalDate recruitmentEndDate,
        Integer semesterYear,
        String semesterType,
        String dayOfWeek,
        LocalTime startTime,
        String studyType,
        Long instructorId,
        String instructorName,
        String instructorBojHandle) {

    // Todo: 변경 요구사항에 맞춰 수정
    public static StudyDetailResponse from(Study study) {
        return new StudyDetailResponse(
                study.getId(),
                study.getName(),
                study.getIntroduction(),
                study.getRecruitment().getDateTimeRange().getStartDateTime().toLocalDate(),
                study.getRecruitment().getDateTimeRange().getEndDateTime().toLocalDate(),
                study.getSemester().getSemesterYear(),
                study.getSemester().getSemesterType().getValue(),
                null,
                null,
                null,
                study.getInstructor().getId(),
                study.getInstructor().getName(),
                study.getInstructor().getBojHandle());
    }
}
