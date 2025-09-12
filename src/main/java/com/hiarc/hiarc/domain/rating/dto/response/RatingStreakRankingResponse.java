package com.hiarc.hiarc.domain.rating.dto.response;

import com.hiarc.hiarc.domain.rating.domain.Division;
import com.hiarc.hiarc.domain.rating.domain.Season;
import com.hiarc.hiarc.domain.rating.dto.RatingStreakRankingDto;
import com.hiarc.hiarc.domain.rating.dto.StreakInfoDto;
import java.time.LocalDate;

public record RatingStreakRankingResponse(
        Long memberId, String name, String bojHandle, Integer tier, Division division, StreakInfoDto streak) {

    public static RatingStreakRankingResponse of(RatingStreakRankingDto dto, LocalDate today, Season season) {
        return new RatingStreakRankingResponse(
                dto.memberId(),
                dto.name(),
                dto.bojHandle(),
                dto.tier().getLevel(),
                dto.division(),
                StreakInfoDto.of(dto.streak(), today, season));
    }
}
