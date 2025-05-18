package com.hiarc.Hiting.domain.admin.dto;

import java.time.LocalDate;
import lombok.AllArgsConstructor;
import lombok.Getter;

@Getter
@AllArgsConstructor
public class RecentSeasonDTO {

    private String name;
    private String handle;
    private Integer tier_level;
    private Integer totalHiting;
    private Integer seasonHiting;
    private LocalDate streakStart;
    private LocalDate streakEnd;
}
