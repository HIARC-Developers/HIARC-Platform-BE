package com.hiarc.hiarc.domain.rating.dao;

import com.hiarc.hiarc.domain.rating.domain.Division;
import com.hiarc.hiarc.domain.rating.domain.Season;
import com.hiarc.hiarc.domain.rating.dto.response.RatingScoreRankingResponse;
import java.util.List;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

/** 시즌 디비전 랭킹. 메서드 시그니처와 응답 형태는 구 {@code SeasonScoreV2RepositoryCustom} 과 같다. */
public interface SeasonScoreV3RepositoryCustom {

    List<RatingScoreRankingResponse> findDivisionRankingBySeason(Division division, Season season);

    Page<RatingScoreRankingResponse> findDivisionRankingBySeason(Division division, Season season, Pageable pageable);
}
