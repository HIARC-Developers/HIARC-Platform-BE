package com.hiarc.hiarc.domain.rating.dto.response;

import com.hiarc.hiarc.domain.rating.domain.Event;
import com.hiarc.hiarc.domain.rating.domain.Season;

public record RatingInfoResponse(RatingSeasonSimpleResponse currentSeason, RatingEventSimpleResponse currentEvent) {

    public static RatingInfoResponse from() {
        return new RatingInfoResponse(null, null);
    }

    public static RatingInfoResponse from(Season season) {
        return new RatingInfoResponse(RatingSeasonSimpleResponse.from(season), null);
    }

    public static RatingInfoResponse from(Season season, Event event) {
        return new RatingInfoResponse(RatingSeasonSimpleResponse.from(season), RatingEventSimpleResponse.from(event));
    }
}
