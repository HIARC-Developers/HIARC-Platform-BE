package com.hiarc.hiarc.domain.award.dto.response;

import com.hiarc.hiarc.domain.award.domain.Award;
import java.time.LocalDate;

public record AdminAwardResponse(
        Long awardId,
        boolean isOfficial,
        Long memberId,
        String memberName,
        String handle,
        String organization,
        String awardName,
        String rank,
        LocalDate awardDate) {
    public static AdminAwardResponse from(Award award) {
        return new AdminAwardResponse(
                award.getId(),
                award.getIsOfficial(),
                award.getMember().getId(),
                award.getMember().getName(),
                award.getMember().getBojHandle(),
                award.getOrganization(),
                award.getName(),
                award.getRank(),
                award.getAwardDate());
    }
}
