package com.hiarc.hiarc.domain.rating.dto.response;

import com.hiarc.hiarc.domain.rating.domain.Season;
import java.time.LocalDateTime;

public record RatingSeasonSimpleResponse(
        Long seasonId, String description, LocalDateTime seasonStartAt, LocalDateTime seasonEndAt) {

    public static RatingSeasonSimpleResponse from(Season season) {
        return new RatingSeasonSimpleResponse(
                season.getId(),
                season.getDescription(),
                season.getDateTimeRange().getStartDateTime(),
                season.getDateTimeRange().getEndDateTime());
    }
}
