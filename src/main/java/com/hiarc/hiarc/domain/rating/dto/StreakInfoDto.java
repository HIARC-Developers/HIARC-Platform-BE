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

    public static StreakInfoDto of(Streak streak, Season season) {
        LocalDate currentServiceDate = Rating.currentServiceDate();
        // 스트릭 데이터의 첫 글자는 기준일이다. 06:00 초기화가 멈춘 뒤(#196)에도 날짜가 하루씩 밀리지 않도록 오늘이 아니라 기준일에서 센다.
        LocalDate dataBasedAt = streak.getDataBasedAt() != null ? streak.getDataBasedAt() : currentServiceDate;
        LocalDate streakStartAt = streak.getStartedAt();
        LocalDate seasonStartAt = season == null
                ? null
                : Rating.calculateServiceDate(season.getDateTimeRange().getStartDateTime());
        Integer currentTotalStreak = streak.getCurrentStreak();
        Integer currentSeasonStreak;
        if (season == null) {
            currentSeasonStreak = null;
        } else {
            if (!streakStartAt.isBefore(seasonStartAt)) {
                currentSeasonStreak = currentTotalStreak;
            } else {
                if (streak.isSolvedToday())
                    currentSeasonStreak =
                            Period.between(seasonStartAt, dataBasedAt).getDays() + 1;
                else {
                    currentSeasonStreak =
                            Period.between(seasonStartAt, dataBasedAt).getDays();
                }
            }
        }

        List<StreakDataDto> streakData = new ArrayList<>();
        for (int i = 0; i < streak.getStreakData().length(); i++) {
            if (streak.getStreakData().charAt(i) == '1') {
                streakData.add(new StreakDataDto(dataBasedAt.minusDays(i), true));
            }
        }

        return new StreakInfoDto(
                currentServiceDate, streakData, streakStartAt, currentTotalStreak, currentSeasonStreak);
    }
}
