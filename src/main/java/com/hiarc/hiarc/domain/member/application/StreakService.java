package com.hiarc.hiarc.domain.member.application;

import com.hiarc.hiarc.domain.member.domain.Member;
import com.hiarc.hiarc.domain.member.dto.response.StreakHeatmapResponse;
import com.hiarc.hiarc.domain.rating.domain.Season;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import org.springframework.stereotype.Service;

@Service
public class StreakService {

    public int calculateSeasonStreakDays(String bitStream, Season currentSeason) {
        if (bitStream == null || bitStream.isEmpty() || currentSeason == null) {
            return 0;
        }

        LocalDate seasonStartDate =
                currentSeason.getDateTimeRange().getStartDateTime().toLocalDate();
        LocalDate seasonEndDate =
                currentSeason.getDateTimeRange().getEndDateTime().toLocalDate();
        LocalDate today = LocalDate.now();
        int seasonStreakDays = 0;

        for (LocalDate date = seasonStartDate; !date.isAfter(seasonEndDate); date = date.plusDays(1)) {
            int dayIndex = (int) java.time.temporal.ChronoUnit.DAYS.between(date, today);
            if (dayIndex >= 0 && dayIndex < bitStream.length() && bitStream.charAt(dayIndex) == '1') {
                seasonStreakDays++;
            }
        }
        return seasonStreakDays;
    }

    public StreakHeatmapResponse calculateStreakHeatmap(Member member) {
        String bitStream = member.getRating().getStreak().getBitStream();

        if (bitStream == null || bitStream.isEmpty()) {
            return StreakHeatmapResponse.builder()
                    .totalActiveDays(0)
                    .currentStreak(0)
                    .longestStreak(0)
                    .dailyActivities(List.of())
                    .build();
        }

        LocalDate today = LocalDate.now();
        List<StreakHeatmapResponse.DailyActivity> dailyActivities = new ArrayList<>();
        int totalActiveDays = 0;
        int longestStreak = 0;
        int currentStreak = 0;

        for (int i = 0; i < bitStream.length(); i++) {
            LocalDate date = today.minusDays(i);
            if (bitStream.charAt(i) == '1') {
                dailyActivities.add(StreakHeatmapResponse.DailyActivity.builder()
                        .date(date)
                        .count(1)
                        .build());
                totalActiveDays++;
                currentStreak++;
            } else {
                dailyActivities.add(StreakHeatmapResponse.DailyActivity.builder()
                        .date(date)
                        .count(0)
                        .build());
                if (currentStreak > longestStreak) {
                    longestStreak = currentStreak;
                }
                currentStreak = 0;
            }
        }
        if (currentStreak > longestStreak) {
            longestStreak = currentStreak;
        }

        return StreakHeatmapResponse.builder()
                .totalActiveDays(totalActiveDays)
                .currentStreak(member.getRating().getStreak().getCurrentStreak())
                .longestStreak(longestStreak)
                .dailyActivities(dailyActivities)
                .build();
    }
}
