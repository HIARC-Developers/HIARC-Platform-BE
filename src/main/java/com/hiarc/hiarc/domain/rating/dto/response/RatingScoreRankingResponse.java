package com.hiarc.hiarc.domain.rating.dto.response;

public record RatingScoreRankingResponse(
        Long memberId,
        String name,
        String bojHandle,
        Integer tier,
        Integer totalScore,
        Integer dailyScore,
        Integer currentSeasonScore,
        Integer currentEventScore) {}
