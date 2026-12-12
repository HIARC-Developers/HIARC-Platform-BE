package com.hiarc.hiarc.domain.award.dto.response;

import com.hiarc.hiarc.domain.award.domain.Award;
import com.hiarc.hiarc.domain.member.domain.MemberDisplay;
import java.time.LocalDate;

public record AwardResponse(
        Long awardId,
        Long memberId,
        String memberName,
        String handle,
        String organization,
        String awardName,
        String awardDetail,
        LocalDate awardDate,
        Boolean isOfficial) {
    public static AwardResponse from(Award award) {
        MemberDisplay member = award.displayMember();
        return new AwardResponse(
                award.getId(),
                member.memberId(),
                member.name(),
                member.handle(),
                award.getOrganization(),
                award.getName(),
                award.getAwardDetail(),
                award.getAwardDate(),
                award.getIsOfficial());
    }
}
