package com.hiarc.hiarc.domain.member.dto.response;

import java.time.LocalDate;
import java.util.List;

public class StreakHeatmapResposne {
    private Integer totalActiveDays;
    private Integer currentStreak;
    private Integer longestStreak;
    private List<DailyActivity> dailyActivities;

    public static class DailyActivity {
        private LocalDate date;
        private int count;
    }
}
