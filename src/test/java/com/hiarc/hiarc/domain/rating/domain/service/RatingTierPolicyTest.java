package com.hiarc.hiarc.domain.rating.domain.service;

import static org.assertj.core.api.Assertions.assertThat;

import com.hiarc.hiarc.domain.rating.domain.Division;
import com.hiarc.hiarc.domain.rating.domain.RatingV3;
import com.hiarc.hiarc.domain.rating.domain.SeasonScoreV3;
import com.hiarc.hiarc.domain.rating.domain.Tier;
import com.hiarc.hiarc.support.fixture.MemberFixture;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/** {@link RatingTierPolicy} 단위 테스트. */
class RatingTierPolicyTest {

    private final RatingTierPolicy policy = new RatingTierPolicy();

    @Test
    @DisplayName("시즌이 아니면 디비전이 티어를 따라간다")
    void followsTierWithoutSeason() {
        RatingV3 rating = RatingV3.createFor(MemberFixture.regularNamed("회원"));

        policy.apply(rating, null, Tier.PLATINUM_5);

        assertThat(rating.getTier()).isEqualTo(Tier.PLATINUM_5);
        assertThat(rating.getDivision()).isEqualTo(Division.DIV_1);
    }

    @Test
    @DisplayName("시즌 중 첫 관측 티어로 시즌 디비전을 정하고, 그 뒤 티어가 올라도 디비전은 그대로다")
    void freezesDivisionAtFirstObservationInSeason() {
        RatingV3 rating = RatingV3.createFor(MemberFixture.regularNamed("회원"));
        SeasonScoreV3 seasonScore = SeasonScoreV3.createFor(null, null);

        policy.apply(rating, seasonScore, Tier.SILVER_1);
        policy.apply(rating, seasonScore, Tier.GOLD_5);

        assertThat(seasonScore.getDivision()).isEqualTo(Division.DIV_3);
        assertThat(rating.getTier()).isEqualTo(Tier.GOLD_5);
        assertThat(rating.getDivision()).isEqualTo(Division.DIV_3);
    }
}
