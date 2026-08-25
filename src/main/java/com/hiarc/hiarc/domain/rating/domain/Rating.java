package com.hiarc.hiarc.domain.rating.domain;

import com.hiarc.hiarc.domain.rating.domain.vo.Streak;
import jakarta.persistence.*;
import java.time.LocalDate;
import java.time.LocalDateTime;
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

    public static LocalDate currentServiceDate() {
        // 서울 (UTC +09:00) 기준, 06:00 서비스 초기화.
        // 06:00 까지 이전일로 간주.
        return LocalDateTime.now().minusHours(6).toLocalDate();
    }

    public static LocalDate calculateServiceDate(LocalDateTime dateTime) {
        // 서울 (UTC +09:00) 기준, 06:00 서비스 초기화.
        // 06:00 까지 이전일로 간주.
        return dateTime.minusHours(6).toLocalDate();
    }

    public void increaseScore(int scoreDiff) {
        this.dailyScore += scoreDiff;
        this.totalScore += scoreDiff;

        if (this.dailyScore >= this.getRequireScoreForDailyStreak()) {
            this.streak.completeDailyStreak();
        }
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
