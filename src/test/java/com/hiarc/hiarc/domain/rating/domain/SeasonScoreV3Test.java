package com.hiarc.hiarc.domain.rating.domain;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;

/** {@link SeasonScoreV3} 엔티티 단위 테스트. */
class SeasonScoreV3Test {

    @Test
    @DisplayName("점수 0 · 랭킹 null · 디비전 null 로 시작한다")
    void initialState() {
        SeasonScoreV3 score = SeasonScoreV3.createFor(null, null);

        assertThat(score.getScore()).isZero();
        assertThat(score.getRanking()).isNull();
        assertThat(score.getDivision()).isNull();
    }

    @ParameterizedTest(name = "{0}")
    @EnumSource(
            value = Tier.class,
            names = {"UNRATED", "SILVER_1", "GOLD_5", "GOLD_1", "PLATINUM_5", "MASTER"})
    @DisplayName("첫 호출은 티어의 디비전을 스냅샷으로 남긴다")
    void snapshotsDivision(Tier tier) {
        SeasonScoreV3 score = SeasonScoreV3.createFor(null, null);

        score.updateDivision(tier);

        assertThat(score.getDivision()).isEqualTo(RatingTest.expectedDivision(tier));
    }

    @Test
    @DisplayName("두 번째 호출은 무시된다 — 시즌 시작 시점 스냅샷이다")
    void keepsFirstSnapshot() {
        SeasonScoreV3 score = SeasonScoreV3.createFor(null, null);
        score.updateDivision(Tier.SILVER_1);

        score.updateDivision(Tier.RUBY_1);

        assertThat(score.getDivision()).isEqualTo(Division.DIV_3);
    }

    @Test
    @DisplayName("점수가 누적되고 랭킹을 덮어쓸 수 있다")
    void scoreAndRanking() {
        SeasonScoreV3 score = SeasonScoreV3.createFor(null, null);

        score.increaseScore(5);
        score.increaseScore(7);
        score.updateRanking(3);
        score.updateRanking(2);

        assertThat(score.getScore()).isEqualTo(12);
        assertThat(score.getRanking()).isEqualTo(2);
    }
}
