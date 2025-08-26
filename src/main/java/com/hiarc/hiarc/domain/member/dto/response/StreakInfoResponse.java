package com.hiarc.hiarc.domain.member.dto.response;

import java.time.LocalDate;

public record StreakInfoResponse(
        Integer totalStreakDays, LocalDate streakStartDate, Integer seasonStreakDays, Integer seasonTotalDays) {}
