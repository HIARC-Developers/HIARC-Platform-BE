package com.hiarc.hiarc.domain.member.dto.response;

import com.hiarc.hiarc.domain.member.domain.Member;
import com.hiarc.hiarc.domain.member.dto.MemberAwardDto;
import com.hiarc.hiarc.domain.member.dto.MemberRatingDto;
import com.hiarc.hiarc.domain.rating.domain.Division;
import com.hiarc.hiarc.domain.rating.domain.Tier;
import com.hiarc.hiarc.domain.rating.dto.StreakInfoDto;
import java.util.ArrayList;
import java.util.List;

public record MemberProfileResponse(
        String linearSolveHandle,
        String name,
        Division division,
        Tier tier,
        String introduction,
        MemberRatingDto rating,
        StreakInfoDto streak,
        List<MemberAwardDto> award) {

    public static MemberProfileResponse of(
            Member member, MemberRatingDto rating, StreakInfoDto streak, List<MemberAwardDto> awards) {
        return new MemberProfileResponse(
                member.getLinearSolveHandle(),
                member.getName(),
                member.getRatingV2() != null ? member.getRatingV2().getDivision() : null,
                member.getRatingV2() != null ? member.getRatingV2().getTier() : null,
                member.getIntroduction(),
                rating,
                streak,
                awards != null ? awards : new ArrayList<>());
    }
}
