package com.hiarc.hiarc.domain.schedule.dto;

import com.hiarc.hiarc.domain.rating.domain.Event;
import java.time.LocalDateTime;

public record RatingEventScheduleDto(String title, LocalDateTime startDateTime, LocalDateTime endDateTime) {
    public static RatingEventScheduleDto from(Event event) {
        return new RatingEventScheduleDto(
                event.getDescription(),
                event.getDateTimeRange() != null ? event.getDateTimeRange().getStartDateTime() : null,
                event.getDateTimeRange() != null ? event.getDateTimeRange().getEndDateTime() : null);
    }
}
