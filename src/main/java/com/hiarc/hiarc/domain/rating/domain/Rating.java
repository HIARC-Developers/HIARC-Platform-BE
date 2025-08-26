package com.hiarc.hiarc.domain.rating.domain;

import com.hiarc.hiarc.domain.rating.domain.vo.Solved;
import com.hiarc.hiarc.domain.rating.domain.vo.Streak;
import jakarta.persistence.*;
import java.util.ArrayList;
import java.util.List;
import lombok.*;

@Getter
@Entity
@Builder
@AllArgsConstructor
@NoArgsConstructor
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
    @AttributeOverrides({
        @AttributeOverride(name = "bitStream", column = @Column(name = "streak_bit_stream")),
        @AttributeOverride(name = "currentStreak", column = @Column(name = "streak_current_streak")),
        @AttributeOverride(name = "startedAt", column = @Column(name = "streak_started_at"))
    })
    @Builder.Default
    private Streak streak = null;

    @Embedded
    @AttributeOverrides({
        @AttributeOverride(name = "rawStreakData", column = @Column(name = "solved_raw_streak_data")),
        @AttributeOverride(name = "currentStreak", column = @Column(name = "solved_current_streak")),
        @AttributeOverride(name = "startedAt", column = @Column(name = "solved_started_at"))
    })
    @Builder.Default
    private Solved solved = null;

    private Integer totalScore;

    private Integer todayScore;

    @Builder.Default
    @OneToMany(mappedBy = "rating", cascade = CascadeType.ALL)
    private List<SeasonScore> seasonScores = new ArrayList<>();

    @Builder(access = AccessLevel.PRIVATE)
    private Rating(Tier tier, Division division, Streak streak, Solved solved, Integer totalScore, Integer todayScore) {
        this.tier = tier;
        this.division = division;
        this.streak = streak;
        this.solved = solved;
        this.totalScore = totalScore;
        this.todayScore = todayScore;
    }

    public static Rating createEmptyRating() {
        return Rating.builder().build();
    }
}
