package com.hiarc.hiarc.domain.study.dto.request;

import com.hiarc.hiarc.domain.study.domain.Difficulty;
import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;

public record CreateStudyRequest(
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
        Difficulty difficulty) {}
