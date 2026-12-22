package com.hiarc.hiarc.domain.rating.dao;

import com.hiarc.hiarc.domain.rating.domain.Division;
import com.hiarc.hiarc.domain.rating.domain.Event;
import com.hiarc.hiarc.domain.rating.domain.Season;
import com.hiarc.hiarc.domain.rating.dto.response.RatingScoreRankingResponse;
import java.util.List;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

public interface EventScoreV3RepositoryCustom {

    Page<RatingScoreRankingResponse> findRankingByEvent(Season season, Event event, Pageable pageable);

    List<RatingScoreRankingResponse> findRankingByEvent(Season season, Event event);

    List<RatingScoreRankingResponse> findDivisionRankingBySeasonAndEvent(Division division, Season season, Event event);

    Page<RatingScoreRankingResponse> findDivisionRankingBySeasonAndEvent(
            Division division, Season season, Event event, Pageable pageable);
}
