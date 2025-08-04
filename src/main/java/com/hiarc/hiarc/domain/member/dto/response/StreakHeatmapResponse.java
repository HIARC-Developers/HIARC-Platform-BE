package com.hiarc.hiarc.domain.member.dto.response;

import java.util.List;

@Getter
@Builder
public class StreakHeatmapResponse {
    private Integer totalActiveDays;
    private Integer currentStreak;
    private Integer longestStreak;
    private List<String> solvedDates;
}
