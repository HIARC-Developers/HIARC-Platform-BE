package com.hiarc.hiarc.domain.rating.dao;

import com.hiarc.hiarc.domain.rating.domain.Division;
import com.hiarc.hiarc.domain.rating.domain.Season;
import com.hiarc.hiarc.domain.rating.dto.response.RatingScoreRankingResponse;
import java.util.List;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

/** 구 {@link SeasonScoreRepositoryCustom} 의 v2 대응물. 메서드 시그니처와 응답 형태는 동일하다. */
public interface SeasonScoreV2RepositoryCustom {

    List<RatingScoreRankingResponse> findDivisionRankingBySeason(Division division, Season season);

    Page<RatingScoreRankingResponse> findDivisionRankingBySeason(Division division, Season season, Pageable pageable);
}
