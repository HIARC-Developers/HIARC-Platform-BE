package com.hiarc.hiarc.domain.rating.dto;

import com.hiarc.hiarc.domain.rating.domain.Rating;
import com.hiarc.hiarc.domain.rating.domain.Season;
import com.hiarc.hiarc.domain.rating.domain.vo.Streak;
import java.time.LocalDate;
import java.time.Period;
import java.util.ArrayList;
import java.util.List;

public record StreakInfoDto(
        LocalDate today,
        List<StreakDataDto> streakData,
        LocalDate streakStartAt,
        Integer currentTotalStreak,
        Integer currentSeasonStreak) {

    public static StreakInfoDto of(Streak streak, LocalDate today, Season season) {
        LocalDate streakStartAt = streak.getStartedAt();
        LocalDate seasonStartAt = season == null
                ? null
                : Rating.calculateServiceDate(season.getDateTimeRange().getStartDateTime());
        Integer currentTotalStreak = streak.getCurrentStreak();
        Integer currentSeasonStreak;
        if (season == null) {
            currentSeasonStreak = null;
        } else {
            if (streakStartAt.isBefore(seasonStartAt)) {
                currentSeasonStreak = currentTotalStreak;
            } else {
                if (streak.isSolvedToday())
                    currentSeasonStreak = Period.between(seasonStartAt, today).getDays() + 1;
                else {
                    currentSeasonStreak = Period.between(seasonStartAt, today).getDays();
                }
            }
        }

        List<StreakDataDto> streakData = new ArrayList<>();
        for (int i = 0; i < streak.getStreakData().length(); i++) {
            if (streak.getStreakData().charAt(i) == '1') {
                streakData.add(new StreakDataDto(today.minusDays(i), true));
            }
        }

        return new StreakInfoDto(today, streakData, streakStartAt, currentTotalStreak, currentSeasonStreak);
    }
}
