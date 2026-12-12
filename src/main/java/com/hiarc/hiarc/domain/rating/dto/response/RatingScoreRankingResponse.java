package com.hiarc.hiarc.domain.rating.dto.response;

import com.hiarc.hiarc.domain.rating.dto.RatingEventScoreRankingDto;
import com.hiarc.hiarc.domain.rating.dto.RatingScoreRankingDto;
import com.hiarc.hiarc.domain.rating.dto.RatingSeasonScoreRankingDto;

/** 랭킹 한 줄. {@code memberId} 는 새 회원 번호({@code member_v3_id})라 그대로 프로필 조회에 쓸 수 있다. */
public record RatingScoreRankingResponse(
        Long memberId,
        String name,
        String handle,
        Integer tier,
        Integer totalScore,
        Integer dailyScore,
        Integer currentSeasonScore,
        Integer currentEventScore) {

    public static RatingScoreRankingResponse from(RatingScoreRankingDto dto) {
        return new RatingScoreRankingResponse(
                dto.memberId(),
                dto.name(),
                dto.handle(),
                dto.tier().getLevel(),
                dto.totalScore(),
                dto.dailyScore(),
                null,
                null);
    }

    public static RatingScoreRankingResponse from(RatingSeasonScoreRankingDto dto) {
        return new RatingScoreRankingResponse(
                dto.memberId(),
                dto.name(),
                dto.handle(),
                dto.tier().getLevel(),
                dto.totalScore(),
                dto.dailyScore(),
                dto.currentSeasonScore(),
                null);
    }

    public static RatingScoreRankingResponse from(RatingEventScoreRankingDto dto) {
        return new RatingScoreRankingResponse(
                dto.memberId(),
                dto.name(),
                dto.handle(),
                dto.tier().getLevel(),
                dto.totalScore(),
                dto.dailyScore(),
                dto.currentSeasonScore(),
                dto.currentEventScore());
    }
}
