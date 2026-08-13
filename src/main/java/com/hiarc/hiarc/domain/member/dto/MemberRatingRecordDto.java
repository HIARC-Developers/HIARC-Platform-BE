package com.hiarc.hiarc.domain.member.dto;

import com.hiarc.hiarc.domain.rating.domain.Division;
import com.hiarc.hiarc.domain.rating.domain.SeasonScoreV2;

public record MemberRatingRecordDto(String description, Division division, Integer ranking) {

    public static MemberRatingRecordDto from(SeasonScoreV2 seasonScore) {
        return new MemberRatingRecordDto(
                seasonScore.getSeason().getDescription(), seasonScore.getDivision(), seasonScore.getRanking());
    }
}
