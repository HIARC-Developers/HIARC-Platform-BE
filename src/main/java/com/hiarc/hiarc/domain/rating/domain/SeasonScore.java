package com.hiarc.hiarc.domain.rating.domain;

import jakarta.persistence.*;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

@Getter
@Entity
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class SeasonScore {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "season_score_id")
    private Long id;

    private Integer score;

    private Integer rank;

    @ManyToOne(fetch = FetchType.LAZY)
    private Season season;

    @ManyToOne(fetch = FetchType.LAZY)
    private Rating rating;
}
