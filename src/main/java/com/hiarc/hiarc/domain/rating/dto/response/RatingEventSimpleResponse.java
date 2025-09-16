package com.hiarc.hiarc.domain.rating.dto.response;

import com.hiarc.hiarc.domain.rating.domain.Event;
import java.time.LocalDateTime;

public record RatingEventSimpleResponse(
        Long eventId, String description, LocalDateTime eventStartAt, LocalDateTime eventEndAt) {

    public static RatingEventSimpleResponse from(Event event) {
        return new RatingEventSimpleResponse(
                event.getId(),
                event.getDescription(),
                event.getDateTimeRange().getStartDateTime(),
                event.getDateTimeRange().getEndDateTime());
    }
}
