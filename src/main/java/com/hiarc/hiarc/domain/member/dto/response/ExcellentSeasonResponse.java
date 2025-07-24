package com.hiarc.hiarc.domain.member.dto.response;

import com.hiarc.hiarc.domain.rating.domain.SeasonScore;
import lombok.Builder;
import lombok.Getter;

@Getter
@Builder
public class ExcellentSeasonResponse {
    private String seasonName;
    private Integer rank;

    public static ExcellentSeasonResponse of(SeasonScore seasonScore) {
        return ExcellentSeasonResponse.builder()
                .seasonName(seasonScore.getSeason().getDescription())
                .rank(seasonScore.getRank())
                .build();
    }
}
