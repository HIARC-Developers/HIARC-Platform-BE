package com.hiarc.hiarc.domain.rating.dto.response;

import com.hiarc.hiarc.domain.rating.domain.Division;
import com.hiarc.hiarc.domain.rating.domain.Season;
import com.hiarc.hiarc.domain.rating.dto.RatingStreakRankingDto;
import com.hiarc.hiarc.domain.rating.dto.StreakInfoDto;

/** 랭킹 한 줄. {@code memberId} 는 새 회원 번호({@code member_v3_id})라 그대로 프로필 조회에 쓸 수 있다. */
public record RatingStreakRankingResponse(
        Long memberId, String name, String handle, Integer tier, Division division, StreakInfoDto streak) {

    public static RatingStreakRankingResponse of(RatingStreakRankingDto dto, Season season) {
        return new RatingStreakRankingResponse(
                dto.memberId(),
                dto.name(),
                dto.handle(),
                dto.tier().getLevel(),
                dto.division(),
                StreakInfoDto.of(dto.streak(), season));
    }
}
