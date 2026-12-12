package com.hiarc.hiarc.domain.member.dto.response;

import com.hiarc.hiarc.domain.member.domain.MemberV3;
import com.hiarc.hiarc.domain.member.dto.MemberAwardDto;
import com.hiarc.hiarc.domain.member.dto.MemberRatingDto;
import com.hiarc.hiarc.domain.rating.domain.Division;
import com.hiarc.hiarc.domain.rating.domain.Tier;
import com.hiarc.hiarc.domain.rating.dto.StreakInfoDto;
import java.util.ArrayList;
import java.util.List;

public record MemberProfileResponse(
        String handle,
        String name,
        Division division,
        Tier tier,
        String introduction,
        MemberRatingDto rating,
        StreakInfoDto streak,
        List<MemberAwardDto> award) {

    /** 디비전·티어는 #197 이 새 레이팅을 붙이기 전까지 비어 있다. */
    public static MemberProfileResponse of(
            MemberV3 member, MemberRatingDto rating, StreakInfoDto streak, List<MemberAwardDto> awards) {
        return new MemberProfileResponse(
                member.getHandle(),
                member.getName(),
                null,
                null,
                member.getIntroduction(),
                rating,
                streak,
                awards != null ? awards : new ArrayList<>());
    }
}
