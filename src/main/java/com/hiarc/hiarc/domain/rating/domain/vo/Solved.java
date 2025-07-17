package com.hiarc.hiarc.domain.rating.domain.vo;

import jakarta.persistence.Embeddable;
import java.time.LocalDate;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

@Getter
@Embeddable
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class Solved {

    private Byte[] rawStreakData;

    private Integer currentStreak;

    private LocalDate startedAt;
}
