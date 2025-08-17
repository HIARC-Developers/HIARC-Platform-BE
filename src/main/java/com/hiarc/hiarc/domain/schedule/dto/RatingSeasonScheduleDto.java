package com.hiarc.hiarc.domain.schedule.dto;

import com.hiarc.hiarc.domain.rating.domain.Season;
import java.time.LocalDateTime;

public record RatingSeasonScheduleDto(String title, LocalDateTime startDateTime, LocalDateTime endDateTime) {
    public static RatingSeasonScheduleDto from(Season season) {
        return new RatingSeasonScheduleDto(
                season.getDescription(),
                season.getDateTimeRange() != null ? season.getDateTimeRange().getStartDateTime() : null,
                season.getDateTimeRange() != null ? season.getDateTimeRange().getEndDateTime() : null);
    }
}
