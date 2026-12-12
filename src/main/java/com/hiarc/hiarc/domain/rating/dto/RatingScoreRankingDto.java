package com.hiarc.hiarc.domain.rating.dto;

import com.hiarc.hiarc.domain.rating.domain.Tier;

public record RatingScoreRankingDto(
        Long memberId, String name, String handle, Tier tier, Integer totalScore, Integer dailyScore) {}
