package com.hiarc.hiarc.domain.study.dto.response;

import com.hiarc.hiarc.domain.study.domain.Study;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;

public record StudyDetailResponse(
        Long studyId,
        String name,
        String studyStatus,
        String introduction,
        String language,
        Integer currentParticipants,
        Integer maxParticipants,
        LocalDate recruitmentStartDate,
        LocalDate recruitmentEndDate,
        Integer semesterYear,
        String semesterType,
        List<String> scheduledDays,
        LocalTime startTime,
        String studyType,
        Long instructorId,
        String instructorName,
        String instructorBojHandle) {

    public static StudyDetailResponse from(Study study) {
        // recruitment가 null인 경우 기본값 처리
        Integer maxParticipants =
                study.getRecruitment() != null ? study.getRecruitment().getMaxParticipants() : 0;

        LocalDate recruitmentStartDate = study.getRecruitment() != null
                ? study.getRecruitment().getDateTimeRange().getStartDateTime().toLocalDate()
                : null;

        LocalDate recruitmentEndDate = study.getRecruitment() != null
                ? study.getRecruitment().getDateTimeRange().getEndDateTime().toLocalDate()
                : null;

        return new StudyDetailResponse(
                study.getId(),
                study.getName(),
                study.getStudyStatus().getValue(),
                study.getIntroduction(),
                study.getLang(),
                study.getStudents().size(),
                maxParticipants,
                recruitmentStartDate,
                recruitmentEndDate,
                study.getSemester().getSemesterYear(),
                study.getSemester().getSemesterType().getValue(),
                study.getScheduledDay().getDaysOfWeek(),
                study.getStartTime(),
                study.isOnline() ? "온라인" : "오프라인",
                study.getInstructor().getId(),
                study.getInstructor().getName(),
                study.getInstructor().getBojHandle());
    }
}
