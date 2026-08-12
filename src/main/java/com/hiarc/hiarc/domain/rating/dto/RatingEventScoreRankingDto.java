package com.hiarc.hiarc.domain.rating.dto;

import com.hiarc.hiarc.domain.rating.domain.Tier;

public record RatingEventScoreRankingDto(
        Long memberId,
        String name,
        String linearSolveHandle,
        Tier tier,
        Integer totalScore,
        Integer dailyScore,
        Integer currentSeasonScore,
        Integer currentEventScore) {}
