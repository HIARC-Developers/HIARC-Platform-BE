package com.hiarc.hiarc.domain.rating.dto;

import com.hiarc.hiarc.domain.rating.domain.Division;
import com.hiarc.hiarc.domain.rating.domain.Tier;
import com.hiarc.hiarc.domain.rating.domain.vo.Streak;

public record RatingStreakRankingDto(
        Long memberId, String name, String linearSolveHandle, Tier tier, Division division, Streak streak) {}
