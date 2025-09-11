package com.hiarc.hiarc.domain.rating.dto.response;

import com.hiarc.hiarc.domain.rating.dto.RatingScoreRankingDto;

public record RatingScoreRankingResponse(
        Long memberId,
        String name,
        String bojHandle,
        Integer tier,
        Integer totalScore,
        Integer dailyScore,
        Integer currentSeasonScore,
        Integer currentEventScore) {

    public static RatingScoreRankingResponse from(RatingScoreRankingDto dto) {
        return new RatingScoreRankingResponse(
                dto.memberId(),
                dto.name(),
                dto.bojHandle(),
                dto.tier().getLevel(),
                dto.totalScore(),
                dto.dailyScore(),
                dto.currentSeasonScore(),
                dto.currentEventScore());
    }
}
