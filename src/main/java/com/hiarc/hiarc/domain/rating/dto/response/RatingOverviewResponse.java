package com.hiarc.hiarc.domain.rating.dto.response;

import java.util.List;

public record RatingOverviewResponse(
        List<RatingScoreRankingResponse> div1Ranking,
        List<RatingScoreRankingResponse> div2Ranking,
        List<RatingScoreRankingResponse> div3Ranking,
        List<RatingScoreRankingResponse> eventRanking,
        List<RatingStreakRankingResponse> streakRanking) {}
