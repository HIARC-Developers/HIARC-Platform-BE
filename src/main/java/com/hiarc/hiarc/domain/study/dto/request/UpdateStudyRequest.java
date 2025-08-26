package com.hiarc.hiarc.domain.study.dto.request;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;

public record UpdateStudyRequest(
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
        Boolean isPublic) {}
