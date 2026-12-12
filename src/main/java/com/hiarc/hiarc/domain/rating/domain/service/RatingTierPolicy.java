package com.hiarc.hiarc.domain.rating.domain.service;

import com.hiarc.hiarc.domain.rating.domain.RatingV3;
import com.hiarc.hiarc.domain.rating.domain.SeasonScoreV3;
import com.hiarc.hiarc.domain.rating.domain.Tier;
import com.hiarc.hiarc.global.common.annotation.DomainService;

/**
 * 관측한 티어를 레이팅에 반영하는 정책. 시즌 점수와 레이팅 두 애그리거트를 함께 본다.
 *
 * <p>시즌 중이면 시즌 점수의 디비전 스냅샷을 먼저 정하고(처음 한 번만) 레이팅의 디비전을 그 값에 묶는다. 시즌이 아니면 디비전이 티어를 따라간다.
 *
 * <p>점수보다 먼저 불러야 한다. 점수가 먼저 반영되면 아직 UNRATED 인 티어로 시즌 디비전이 굳고, 스트릭 임계도 낮은 티어 기준으로 판정된다.
 */
@DomainService
public class RatingTierPolicy {

    /** @param seasonScore 진행 중인 시즌의 이 학회원 점수. 시즌이 아니면 {@code null} */
    public void apply(RatingV3 rating, SeasonScoreV3 seasonScore, Tier tier) {
        if (seasonScore == null) {
            rating.updateTier(tier, null);
            return;
        }
        seasonScore.updateDivision(tier);
        rating.updateTier(tier, seasonScore.getDivision());
    }
}
