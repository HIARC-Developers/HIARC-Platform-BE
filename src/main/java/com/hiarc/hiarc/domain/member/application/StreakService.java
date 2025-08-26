package com.hiarc.hiarc.domain.member.application;

import com.hiarc.hiarc.domain.member.domain.Member;
import com.hiarc.hiarc.domain.member.dto.response.StreakHeatmapResponse;
import com.hiarc.hiarc.domain.rating.domain.Season;
import java.time.LocalDate;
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
        return member.calculateStreakHeatmap();
    }
}
