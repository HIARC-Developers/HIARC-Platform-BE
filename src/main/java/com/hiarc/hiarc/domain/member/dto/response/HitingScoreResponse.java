package com.hiarc.hiarc.domain.member.dto.response;

import lombok.Builder;
import lombok.Getter;

@Getter
@Builder
public class HitingScoreResponse {
    private Integer seasonScore;
    private Integer totalScore;
    private Integer todayScore;
}
