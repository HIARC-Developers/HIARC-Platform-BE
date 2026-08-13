package com.hiarc.hiarc.domain.rating.dao;

import com.hiarc.hiarc.domain.rating.domain.Division;
import com.hiarc.hiarc.domain.rating.domain.Event;
import com.hiarc.hiarc.domain.rating.domain.Season;
import com.hiarc.hiarc.domain.rating.dto.response.RatingScoreRankingResponse;
import java.util.List;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

/** 구 {@link EventScoreRepositoryCustom} 의 v2 대응물. 메서드 시그니처와 응답 형태는 동일하다. */
public interface EventScoreV2RepositoryCustom {

    Page<RatingScoreRankingResponse> findRankingByEvent(Season season, Event event, Pageable pageable);

    List<RatingScoreRankingResponse> findRankingByEvent(Season season, Event event);

    List<RatingScoreRankingResponse> findDivisionRankingBySeasonAndEvent(Division division, Season season, Event event);

    Page<RatingScoreRankingResponse> findDivisionRankingBySeasonAndEvent(
            Division division, Season season, Event event, Pageable pageable);
}
