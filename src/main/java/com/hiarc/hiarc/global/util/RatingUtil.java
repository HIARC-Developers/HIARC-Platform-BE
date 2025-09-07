package com.hiarc.hiarc.global.util;

import com.hiarc.hiarc.domain.rating.domain.Tier;
import com.hiarc.hiarc.global.solvedac.dto.ProblemStatsDto;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor
public class RatingUtil {

    public void updateRatingStats(String bojHandle, List<ProblemStatsDto> problemStats) {}

    public void updateRatingTier(String bojHandle, Tier tier) {}
}
