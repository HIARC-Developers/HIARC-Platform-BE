package com.hiarc.hiarc.domain.award.dto.request;

import com.hiarc.hiarc.domain.award.domain.AwardStatus;
import com.hiarc.hiarc.domain.award.domain.AwardType;
import java.time.LocalDate;
import lombok.Getter;

@Getter
public class AdminAwardUpdateRequest {
    private LocalDate competitionDate;
    private String competitionName;
    private String awardDetail;
    private AwardType awardType;
    private AwardStatus awardStatus;
    private String organizer;
    private String prize;
}
