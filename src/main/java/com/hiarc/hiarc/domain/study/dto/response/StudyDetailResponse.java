package com.hiarc.hiarc.domain.study.dto.response;

import com.hiarc.hiarc.domain.member.domain.Member;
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
    public static StudyDetailResponse from(Study study, Member instructor) {
        return new StudyDetailResponse(
                study.getId(),
                study.getName(),
                study.getIntroduction(),
                study.getRecruitment().getDateTimeRange().getStartDateTime().toLocalDate(),
                study.getRecruitment().getDateTimeRange().getEndDateTime().toLocalDate(),
                study.getSemester().getSemesterYear(),
                study.getSemester().getSemesterType().getValue(),
                study.getDayOfWeek().name(),
                study.getTimeRange().getStartTime(),
                study.getStudyFormat().getValue(),
                instructor.getId(),
                instructor.getName(),
                instructor.getBojHandle());
    }
}
