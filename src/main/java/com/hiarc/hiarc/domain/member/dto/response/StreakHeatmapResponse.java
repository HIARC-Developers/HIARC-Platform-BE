package com.hiarc.hiarc.domain.member.dto.response;

import java.util.List;

public record StreakHeatmapResponse(
        Integer totalActiveDays, Integer currentStreak, Integer longestStreak, List<String> solvedDates) {}
