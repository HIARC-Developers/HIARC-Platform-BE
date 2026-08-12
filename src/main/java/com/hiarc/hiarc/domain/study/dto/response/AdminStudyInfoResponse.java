package com.hiarc.hiarc.domain.study.dto.response;

import com.hiarc.hiarc.domain.study.domain.Study;
import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;

public record AdminStudyInfoResponse(
        String name,
        String linearSolveHandle,
        Boolean isGroupStudy,
        Long semesterId,
        LocalDate startDate,
        LocalDate endDate,
        List<DayOfWeek> scheduledDays,
        LocalTime startTime,
        Boolean isOnline,
        String lang,
        String introduction,
        LocalDate recruitmentStartAt,
        LocalDate recruitmentEndAt,
        String precaution,
        Boolean isPublic) {

    public static AdminStudyInfoResponse from(Study study) {
        return new AdminStudyInfoResponse(
                study.getName(),
                study.getInstructor().getLinearSolveHandle(),
                study.isGroupStudy(),
                study.getSemester().getId(),
                study.getDateRange() != null ? study.getDateRange().getStartDate() : null,
                study.getDateRange() != null ? study.getDateRange().getEndDate() : null,
                study.getScheduledDays(),
                study.getStartTime(),
                study.getIsOnline(),
                study.getLang(),
                study.getIntroduction(),
                study.getRecruitment() != null ? study.getRecruitment().getStartDate() : null,
                study.getRecruitment() != null ? study.getRecruitment().getEndDate() : null,
                study.getRecruitment() != null ? study.getRecruitment().getPrecaution() : null,
                study.getIsPublic());
    }
}
