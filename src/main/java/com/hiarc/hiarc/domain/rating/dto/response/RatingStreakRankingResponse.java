package com.hiarc.hiarc.domain.rating.dto.response;

import com.hiarc.hiarc.domain.rating.domain.Division;
import com.hiarc.hiarc.domain.rating.domain.Season;
import com.hiarc.hiarc.domain.rating.dto.RatingStreakRankingDto;
import com.hiarc.hiarc.domain.rating.dto.StreakInfoDto;

public record RatingStreakRankingResponse(
        Long memberId, String name, String linearSolveHandle, Integer tier, Division division, StreakInfoDto streak) {

    public static RatingStreakRankingResponse of(RatingStreakRankingDto dto, Season season) {
        return new RatingStreakRankingResponse(
                dto.memberId(),
                dto.name(),
                dto.linearSolveHandle(),
                dto.tier().getLevel(),
                dto.division(),
                StreakInfoDto.of(dto.streak(), season));
    }
}
