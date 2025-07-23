package com.hiarc.hiarc.domain.member.dto.response;

import com.hiarc.hiarc.domain.rating.domain.SeasonScore;
import lombok.Builder;
import lombok.Getter;

@Getter
@Builder
public class HitingScoreResponse {
    private SeasonScore seasonScore;
    private Integer totalScore;
    private Integer todayScore;
}
