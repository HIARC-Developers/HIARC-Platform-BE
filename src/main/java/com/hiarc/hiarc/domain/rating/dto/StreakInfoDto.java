package com.hiarc.hiarc.domain.rating.dto;

import java.time.LocalDate;
import java.util.List;

public record StreakInfoDto(
        LocalDate today,
        List<StreakDataDto> streakData,
        LocalDate streakStartAt,
        Integer currentTotalStreak,
        Integer currentSeasonStreak) {}
