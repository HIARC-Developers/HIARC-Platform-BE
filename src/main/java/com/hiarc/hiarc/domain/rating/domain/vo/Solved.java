package com.hiarc.hiarc.domain.rating.domain.vo;

import jakarta.persistence.Embeddable;
import jakarta.persistence.Lob;
import java.time.LocalDate;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;

@Getter
@Embeddable
@AllArgsConstructor
@NoArgsConstructor
public class Solved {

    @Lob
    private byte[] rawStreakData;

    private Integer currentStreak;

    private LocalDate startedAt;
}
