package com.hiarc.hiarc.domain.member.dto.response;

import java.time.LocalDate;
import java.util.List;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;

@Getter
@Builder
public class StreakHeatmapResponse {
    private Integer totalActiveDays;
    private Integer currentStreak;
    private Integer longestStreak;
    private List<DailyActivity> dailyActivities;

    @Getter
    @Builder
    @AllArgsConstructor
    public static class DailyActivity {
        private LocalDate date;
        private int count;
    }
}
