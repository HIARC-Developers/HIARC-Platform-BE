package com.hiarc.hiarc.domain.study.dto.request;

import jakarta.validation.constraints.NotNull;
import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;

public record CreateStudyRequest(
        @NotNull String name,
        @NotNull String linearSolveHandle,
        @NotNull Boolean isGroupStudy,
        @NotNull Long semesterId,
        @NotNull LocalDate startDate,
        @NotNull LocalDate endDate,
        @NotNull List<DayOfWeek> scheduledDays,
        @NotNull LocalTime startTime,
        @NotNull Boolean isOnline,
        @NotNull String lang,
        @NotNull String introduction,
        @NotNull LocalDate recruitmentStartAt,
        @NotNull LocalDate recruitmentEndAt,
        String precaution,
        @NotNull Boolean isPublic) {}
