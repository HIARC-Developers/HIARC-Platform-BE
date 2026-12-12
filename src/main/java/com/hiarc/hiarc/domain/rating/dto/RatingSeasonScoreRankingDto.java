package com.hiarc.hiarc.domain.rating.dto;

import com.hiarc.hiarc.domain.rating.domain.Tier;

public record RatingSeasonScoreRankingDto(
        Long memberId,
        String name,
        String handle,
        Tier tier,
        Integer totalScore,
        Integer dailyScore,
        Integer currentSeasonScore) {}
