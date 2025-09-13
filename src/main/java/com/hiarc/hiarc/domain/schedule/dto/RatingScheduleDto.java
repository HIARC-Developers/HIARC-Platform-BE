package com.hiarc.hiarc.domain.schedule.dto;

import com.hiarc.hiarc.domain.rating.domain.Event;
import com.hiarc.hiarc.domain.rating.domain.Season;

public record RatingScheduleDto(RatingSeasonScheduleDto season, RatingEventScheduleDto event) {
    public static RatingScheduleDto of(Season season, Event event) {
        return new RatingScheduleDto(
                season != null ? RatingSeasonScheduleDto.from(season) : null,
                event != null ? RatingEventScheduleDto.from(event) : null);
    }
}
