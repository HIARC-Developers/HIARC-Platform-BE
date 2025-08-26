package com.hiarc.hiarc.domain.member.dto.response;

import com.hiarc.hiarc.domain.member.domain.Member;
import com.hiarc.hiarc.domain.member.dto.MemberAwardDto;
import com.hiarc.hiarc.domain.member.dto.MemberRatingDto;
import com.hiarc.hiarc.domain.member.dto.MemberStreakDto;
import com.hiarc.hiarc.domain.rating.domain.Division;
import com.hiarc.hiarc.domain.rating.domain.Tier;
import java.util.ArrayList;
import java.util.List;

public record MemberProfileResponse(
        String bojHandle,
        String name,
        Division division,
        Tier tier,
        String introduction,
        MemberRatingDto rating,
        MemberStreakDto streak,
        List<MemberAwardDto> award) {

    public static MemberProfileResponse of(
            Member member, MemberRatingDto rating, MemberStreakDto streak, List<MemberAwardDto> awards) {
        return new MemberProfileResponse(
                member.getBojHandle(),
                member.getName(),
                member.getRating() != null ? member.getRating().getDivision() : null,
                member.getRating() != null ? member.getRating().getTier() : null,
                member.getIntroduction(),
                rating,
                streak,
                awards != null ? awards : new ArrayList<>());
    }
}
