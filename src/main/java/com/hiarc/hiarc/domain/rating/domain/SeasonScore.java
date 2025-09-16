package com.hiarc.hiarc.domain.rating.domain;

import jakarta.persistence.*;
import lombok.*;

@Getter
@Entity
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class SeasonScore {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "season_score_id")
    private Long id;

    private Integer score;

    // 아카이빙용. 시즌 시작할때 초기화하고 변하면 안됨.
    @Enumerated(EnumType.STRING)
    private Division division;

    private Integer ranking;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "season_id")
    private Season season;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "rating_id")
    private Rating rating;

    @Builder(access = AccessLevel.PRIVATE)
    private SeasonScore(Integer score, Division division, Integer ranking, Season season, Rating rating) {
        this.score = score;
        this.division = division;
        this.ranking = ranking;
        this.season = season;
        this.rating = rating;
    }

    public static SeasonScore createSeasonScore(Season season, Rating rating) {
        return SeasonScore.builder()
                .score(0)
                .division(rating.getDivision())
                .season(season)
                .rating(rating)
                .build();
    }

    public void updateDivision(Tier tier) {
        if (tier.getLevel() >= Tier.PLATINUM_5.getLevel()) {
            this.division = Division.DIV_1;
        } else if (tier.getLevel() >= Tier.GOLD_5.getLevel()) {
            this.division = Division.DIV_2;
        } else {
            this.division = Division.DIV_3;
        }
    }

    public void increaseScore(int scoreDiff) {
        this.score += scoreDiff;
    }

    public void updateRanking(Integer ranking) {
        this.ranking = ranking;
    }
}
