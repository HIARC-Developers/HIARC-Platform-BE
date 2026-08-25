package com.hiarc.hiarc.domain.award.dto.response;

import com.hiarc.hiarc.domain.award.domain.Award;
import java.time.LocalDate;

public record AwardResponse(
        Long awardId,
        Long memberId,
        String memberName,
        String linearSolveHandle,
        String organization,
        String awardName,
        String awardDetail,
        LocalDate awardDate,
        Boolean isOfficial) {
    public static AwardResponse from(Award award) {
        return new AwardResponse(
                award.getId(),
                award.getMember().getId(),
                award.getMember().getName(),
                award.getMember().getLinearSolveHandle(),
                award.getOrganization(),
                award.getName(),
                award.getAwardDetail(),
                award.getAwardDate(),
                award.getIsOfficial());
    }
}
