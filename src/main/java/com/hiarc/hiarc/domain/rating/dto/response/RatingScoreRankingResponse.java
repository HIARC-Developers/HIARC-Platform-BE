package com.hiarc.hiarc.domain.rating.dto.response;

import com.hiarc.hiarc.domain.rating.domain.Tier;

public record RatingScoreRankingResponse(
        Long memberId,
        String name,
        String bojHandle,
        Tier tier,
        Integer totalScore,
        Integer dailyScore,
        Integer currentSeasonScore,
        Integer currentEventScore) {}
