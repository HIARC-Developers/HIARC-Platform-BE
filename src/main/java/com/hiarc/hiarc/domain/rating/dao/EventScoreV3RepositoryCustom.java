package com.hiarc.hiarc.domain.rating.dao;

import com.hiarc.hiarc.domain.rating.domain.Division;
import com.hiarc.hiarc.domain.rating.domain.Event;
import com.hiarc.hiarc.domain.rating.domain.Season;
import com.hiarc.hiarc.domain.rating.dto.response.RatingScoreRankingResponse;
import java.util.List;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

/** 이벤트 랭킹. 메서드 시그니처와 응답 형태는 구 {@code EventScoreV2RepositoryCustom} 과 같다. */
public interface EventScoreV3RepositoryCustom {

    Page<RatingScoreRankingResponse> findRankingByEvent(Season season, Event event, Pageable pageable);

    List<RatingScoreRankingResponse> findRankingByEvent(Season season, Event event);

    List<RatingScoreRankingResponse> findDivisionRankingBySeasonAndEvent(Division division, Season season, Event event);

    Page<RatingScoreRankingResponse> findDivisionRankingBySeasonAndEvent(
            Division division, Season season, Event event, Pageable pageable);
}
