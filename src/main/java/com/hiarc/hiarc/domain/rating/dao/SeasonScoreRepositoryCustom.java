package com.hiarc.hiarc.domain.rating.dao;

import com.hiarc.hiarc.domain.rating.domain.Season;
import com.hiarc.hiarc.domain.rating.dto.response.RatingScoreRankingResponse;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

public interface SeasonScoreRepositoryCustom {

    Page<RatingScoreRankingResponse> findRankingBySeason(Season season, Pageable pageable);
}
