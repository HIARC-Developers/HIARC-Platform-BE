package com.hiarc.hiarc.domain.rating.dto.response;

import com.hiarc.hiarc.domain.rating.dto.RatingEventScoreRankingDto;
import com.hiarc.hiarc.domain.rating.dto.RatingScoreRankingDto;
import com.hiarc.hiarc.domain.rating.dto.RatingSeasonScoreRankingDto;

public record RatingScoreRankingResponse(
        Long memberId,
        String name,
        String linearSolveHandle,
        Integer tier,
        Integer totalScore,
        Integer dailyScore,
        Integer currentSeasonScore,
        Integer currentEventScore) {

    public static RatingScoreRankingResponse from(RatingScoreRankingDto dto) {
        return new RatingScoreRankingResponse(
                dto.memberId(),
                dto.name(),
                dto.linearSolveHandle(),
                dto.tier().getLevel(),
                dto.totalScore(),
                dto.dailyScore(),
                null,
                null);
    }

    public static RatingScoreRankingResponse from(RatingSeasonScoreRankingDto dto) {
        return new RatingScoreRankingResponse(
                dto.memberId(),
                dto.name(),
                dto.linearSolveHandle(),
                dto.tier().getLevel(),
                dto.totalScore(),
                dto.dailyScore(),
                dto.currentSeasonScore(),
                null);
    }

    public static RatingScoreRankingResponse from(RatingEventScoreRankingDto dto) {
        return new RatingScoreRankingResponse(
                dto.memberId(),
                dto.name(),
                dto.linearSolveHandle(),
                dto.tier().getLevel(),
                dto.totalScore(),
                dto.dailyScore(),
                dto.currentSeasonScore(),
                dto.currentEventScore());
    }
}
