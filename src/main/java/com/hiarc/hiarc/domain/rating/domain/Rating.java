package com.hiarc.hiarc.domain.rating.domain;

import com.hiarc.hiarc.domain.rating.domain.vo.Solved;
import com.hiarc.hiarc.domain.rating.domain.vo.Streak;
import jakarta.persistence.*;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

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

    @Embedded
    private Solved solved;

    private Integer totalScore;

    private Integer todayScore;
}
