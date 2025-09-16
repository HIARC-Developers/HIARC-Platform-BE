package com.hiarc.hiarc.domain.rating.dto.response;

import com.hiarc.hiarc.domain.rating.domain.Rating;
import com.hiarc.hiarc.domain.rating.dto.SolvedCountDto;
import java.util.List;

public record MemberRatingInfoResponse(
        Integer tier,
        Integer totalScore,
        Integer dailyScore,
        Integer currentSeasonScore,
        Integer currentEventScore,
        List<SolvedCountDto> solvedCounts) {

    public static MemberRatingInfoResponse from(Rating rating, Integer seasonScore, Integer eventScore) {
        return new MemberRatingInfoResponse(
                rating.getTier().getLevel(),
                rating.getTotalScore(),
                rating.getDailyScore(),
                seasonScore,
                eventScore,
                SolvedCountDto.from(rating.getSolved()));
    }
}
