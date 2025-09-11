package com.hiarc.hiarc.domain.rating.dto.response;

import com.hiarc.hiarc.domain.rating.domain.Division;
import com.hiarc.hiarc.domain.rating.domain.Tier;
import com.hiarc.hiarc.domain.rating.dto.StreakInfoDto;

public record RatingStreakRankingResponse(
        Long memberId, String name, String bojHandle, Tier tier, Division division, StreakInfoDto streak) {}
