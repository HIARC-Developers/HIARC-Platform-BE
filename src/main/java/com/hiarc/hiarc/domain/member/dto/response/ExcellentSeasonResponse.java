package com.hiarc.hiarc.domain.member.dto.response;

import com.hiarc.hiarc.domain.rating.domain.SeasonScore;

public record ExcellentSeasonResponse(String seasonName, Integer ranking) {

    public static ExcellentSeasonResponse of(SeasonScore seasonScore) {
        return new ExcellentSeasonResponse(seasonScore.getSeason().getDescription(), seasonScore.getRanking());
    }
}
