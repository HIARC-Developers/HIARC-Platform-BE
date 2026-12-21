package com.hiarc.hiarc.domain.rating.domain;

import com.hiarc.hiarc.domain.rating.domain.vo.Streak;
import jakarta.persistence.*;
import lombok.*;

@Getter
@Entity
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class Rating {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "rating_id")
    private Long Id;

    @Enumerated(EnumType.STRING)
    private Tier tier;

    @Enumerated(EnumType.STRING)
    private Division division;

    @Embedded
    private Streak streak;

    private Integer totalScore;

    private Integer dailyScore;

    @Builder(access = AccessLevel.PRIVATE)
    private Rating(Tier tier, Division division, Streak streak, Integer totalScore, Integer dailyScore) {
        this.tier = tier;
        this.division = division;
        this.streak = streak;
        this.totalScore = totalScore;
        this.dailyScore = dailyScore;
    }

    public static Rating createEmptyRating() {
        return Rating.builder()
                .tier(Tier.UNRATED)
                .division(Division.DIV_3)
                .streak(Streak.createEmptyStreak())
                .totalScore(0)
                .dailyScore(0)
                .build();
    }

    public void updateTierAndDivision(Tier tier) {
        this.tier = tier;
        this.division = tier.toDivision();
    }

    public int getRequireScoreForDailyStreak() {
        if (tier.getLevel() >= Tier.PLATINUM_5.getLevel()) {
            return Tier.GOLD_5.getTierRating();
        } else if (tier.getLevel() >= Tier.GOLD_5.getLevel()) {
            return Tier.SILVER_5.getTierRating();
        } else {
            return Tier.BRONZE_5.getTierRating(); // UNRATED, BRONZE_5 레이팅 동일 -> BRONZE_5 로 표기
        }
    }
}
