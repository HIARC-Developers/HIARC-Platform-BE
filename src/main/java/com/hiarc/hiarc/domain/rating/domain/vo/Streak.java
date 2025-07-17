package com.hiarc.hiarc.domain.rating.domain.vo;

import jakarta.persistence.Embeddable;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

@Getter
@Embeddable
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class Streak {

    private String rawSolvedData;

    private Integer totalSolved;
}
