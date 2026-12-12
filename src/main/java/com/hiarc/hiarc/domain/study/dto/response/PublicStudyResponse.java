package com.hiarc.hiarc.domain.study.dto.response;

import com.hiarc.hiarc.domain.common.status.ActiveStatus;
import com.hiarc.hiarc.domain.study.domain.Study;
import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;

public record PublicStudyResponse(
        Long studyId,
        String studyName,
        Long instructorId,
        String instructorName,
        LocalDate startDate,
        LocalDate endDate,
        String introduction,
        List<DayOfWeek> scheduledDays,
        LocalTime startTime,
        Boolean isOnline,
        ActiveStatus activeStatus,
        Boolean isEnrolled) {
    public static PublicStudyResponse from(Study study, Boolean isEnrolled) {
        return new PublicStudyResponse(
                study.getId(),
                study.getName(),
                study.displayInstructor().memberId(),
                study.displayInstructor().name(),
                study.getDateRange() != null ? study.getDateRange().getStartDate() : null,
                study.getDateRange() != null ? study.getDateRange().getEndDate() : null,
                study.getIntroduction(),
                study.getScheduledDays(),
                study.getStartTime(),
                study.getIsOnline(),
                study.getStudyStatus(),
                isEnrolled);
    }
}
