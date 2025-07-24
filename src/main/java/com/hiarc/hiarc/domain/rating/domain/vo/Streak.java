package com.hiarc.hiarc.domain.rating.domain.vo;

import jakarta.persistence.Embeddable;
import java.time.LocalDate;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;

@Getter
@Embeddable
@AllArgsConstructor
@NoArgsConstructor
public class Streak {

    private String bitStream;

    private Integer currentStreak;

    private LocalDate startedAt;
}
