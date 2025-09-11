package com.hiarc.hiarc.domain.rating.dao;

import com.hiarc.hiarc.domain.rating.domain.Event;
import com.hiarc.hiarc.domain.rating.dto.response.RatingScoreRankingResponse;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

public interface EventScoreRepositoryCustom {

    Page<RatingScoreRankingResponse> findRankingByEvent(Event event, Pageable pageable);
}
