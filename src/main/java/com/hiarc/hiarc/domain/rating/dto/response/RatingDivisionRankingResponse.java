package com.hiarc.hiarc.domain.rating.dto.response;

import java.util.List;

public record RatingDivisionRankingResponse(Integer streakRatio, List<RatingScoreRankingResponse> ranking) {}
