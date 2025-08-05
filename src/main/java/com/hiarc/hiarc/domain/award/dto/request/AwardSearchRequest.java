package com.hiarc.hiarc.domain.award.dto.request;

import com.hiarc.hiarc.domain.award.domain.AwardStatus;
import java.time.LocalDate;
import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
public class AwardSearchRequest {
    private String organizer;
    private String competitionName;
    private String name;
    private LocalDate competitionDate;
    private String adminHandle;
    private AwardStatus awardStatus;
}
