package com.hiarc.hiarc.domain.rating.dto.response;

import com.hiarc.hiarc.domain.rating.dto.SolvedCountDto;
import java.util.List;

public record MemberRatingInfoResponse(
        Integer tier,
        Integer totalScore,
        Integer dailyScore,
        Integer currentSeasonScore,
        Integer currentEventScore,
        List<SolvedCountDto> solvedCounts) {}
