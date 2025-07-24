package com.hiarc.hiarc.domain.member.dto.response;

import java.time.LocalDate;
import lombok.Builder;
import lombok.Getter;

@Getter
@Builder
public class StreakInfoResponse {
    private Integer totalStreakDays;
    private LocalDate streakStartDate;
    private Integer seasonStreakDays;
    private Integer seasonTotalDays;
}
