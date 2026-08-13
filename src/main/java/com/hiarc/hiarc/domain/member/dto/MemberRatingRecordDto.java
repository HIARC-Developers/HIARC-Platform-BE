package com.hiarc.hiarc.domain.member.dto;

import com.hiarc.hiarc.domain.rating.domain.Division;
import com.hiarc.hiarc.domain.rating.domain.SeasonScore;
import com.hiarc.hiarc.domain.rating.domain.SeasonScoreV2;

public record MemberRatingRecordDto(String description, Division division, Integer ranking) {

    public static MemberRatingRecordDto from(SeasonScore seasonScore) {
        return new MemberRatingRecordDto(
                seasonScore.getSeason().getDescription(), seasonScore.getDivision(), seasonScore.getRanking());
    }

    /** v2 대응 팩터리. 응답 형태는 동일하다 — 프론트 계약을 바꾸지 않는다. */
    public static MemberRatingRecordDto from(SeasonScoreV2 seasonScore) {
        return new MemberRatingRecordDto(
                seasonScore.getSeason().getDescription(), seasonScore.getDivision(), seasonScore.getRanking());
    }
}
