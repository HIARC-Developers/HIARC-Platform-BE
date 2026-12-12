package com.hiarc.hiarc.domain.rating.dto.response;

import com.hiarc.hiarc.domain.rating.dto.RatingEventScoreRankingDto;
import com.hiarc.hiarc.domain.rating.dto.RatingScoreRankingDto;
import com.hiarc.hiarc.domain.rating.dto.RatingSeasonScoreRankingDto;

/**
 * 랭킹 한 줄.
 *
 * <p>{@code memberId} 는 #197 이 새 레이팅을 붙이기 전까지 항상 {@code null} 이다. 지금 랭킹은 구 회원 기록이고, 구 회원 번호로는 프로필을 열 수
 * 없다({@code GET /members/{id}} 는 새 회원 번호만 받는다).
 */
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
                null, dto.name(), dto.handle(), dto.tier().getLevel(), dto.totalScore(), dto.dailyScore(), null, null);
    }

    public static RatingScoreRankingResponse from(RatingSeasonScoreRankingDto dto) {
        return new RatingScoreRankingResponse(
                null,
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
                null,
                dto.name(),
                dto.handle(),
                dto.tier().getLevel(),
                dto.totalScore(),
                dto.dailyScore(),
                dto.currentSeasonScore(),
                dto.currentEventScore());
    }
}
