package com.hiarc.hiarc.domain.rating.dto.response;

import com.hiarc.hiarc.domain.rating.domain.Division;
import com.hiarc.hiarc.domain.rating.domain.Season;
import com.hiarc.hiarc.domain.rating.dto.RatingStreakRankingDto;
import com.hiarc.hiarc.domain.rating.dto.StreakInfoDto;

/**
 * 랭킹 한 줄.
 *
 * <p>{@code memberId} 는 #197 이 새 레이팅을 붙이기 전까지 항상 {@code null} 이다. 지금 랭킹은 구 회원 기록이고, 구 회원 번호로는 프로필을 열 수
 * 없다({@code GET /members/{id}} 는 새 회원 번호만 받는다).
 */
public record RatingStreakRankingResponse(
        Long memberId, String name, String handle, Integer tier, Division division, StreakInfoDto streak) {

    public static RatingStreakRankingResponse of(RatingStreakRankingDto dto, Season season) {
        return new RatingStreakRankingResponse(
                null,
                dto.name(),
                dto.handle(),
                dto.tier().getLevel(),
                dto.division(),
                StreakInfoDto.of(dto.streak(), season));
    }
}
