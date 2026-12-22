package com.hiarc.hiarc.domain.rating.dao;

import com.hiarc.hiarc.domain.rating.domain.Division;
import com.hiarc.hiarc.domain.rating.domain.Season;
import com.hiarc.hiarc.domain.rating.dto.response.RatingScoreRankingResponse;
import java.util.List;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

public interface SeasonScoreV3RepositoryCustom {

    List<RatingScoreRankingResponse> findDivisionRankingBySeason(Division division, Season season);

    Page<RatingScoreRankingResponse> findDivisionRankingBySeason(Division division, Season season, Pageable pageable);
}
