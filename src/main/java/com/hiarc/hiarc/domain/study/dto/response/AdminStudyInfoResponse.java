package com.hiarc.hiarc.domain.study.dto.response;

import com.hiarc.hiarc.domain.study.domain.Difficulty;
import com.hiarc.hiarc.domain.study.domain.Study;
import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;

public record AdminStudyInfoResponse(
        String name,
        String handle,
        Long semesterId,
        LocalDate startDate,
        LocalDate endDate,
        List<DayOfWeek> daysOfWeek,
        LocalTime startTime,
        Boolean isOnline,
        String lang,
        String introduction,
        LocalDate recruitmentStartAt,
        LocalDate recruitmentEndAt,
        String precaution,
        Difficulty difficulty) {

    public static AdminStudyInfoResponse from(Study study) {
        return new AdminStudyInfoResponse(
                study.getName(),
                study.getInstructor().getBojHandle(),
                study.getSemester().getId(),
                study.getDateRange().getStartDate(),
                study.getDateRange().getEndDate(),
                null, // Todo: 구현 필요
                study.getStartTime(),
                study.getIsOnline(),
                study.getLang(),
                study.getIntroduction(),
                study.getRecruitment() != null
                        ? study.getRecruitment().getRecruitmentDateRange().getStartDate()
                        : null,
                study.getRecruitment() != null
                        ? study.getRecruitment().getRecruitmentDateRange().getEndDate()
                        : null,
                study.getRecruitment() != null ? study.getRecruitment().getPrecaution() : null,
                study.getDifficulty());
    }
}
