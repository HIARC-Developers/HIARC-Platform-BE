package com.hiarc.hiarc.domain.rating.dto.response;

import com.hiarc.hiarc.domain.rating.domain.Rating;
import com.hiarc.hiarc.domain.rating.domain.RatingV2;
import com.hiarc.hiarc.domain.rating.dto.SolvedCountDto;
import java.util.List;

public record MemberRatingInfoResponse(
        Integer tier,
        Integer totalScore,
        Integer dailyScore,
        Integer currentSeasonScore,
        Integer currentEventScore,
        List<SolvedCountDto> solvedCounts) {

    public static MemberRatingInfoResponse from(Rating rating, Integer seasonScore, Integer eventScore) {
        return new MemberRatingInfoResponse(
                rating.getTier().getLevel(),
                rating.getTotalScore(),
                rating.getDailyScore(),
                seasonScore,
                eventScore,
                SolvedCountDto.from(rating.getSolved()));
    }

    /**
     * v2 팩터리. <b>필드 구성은 그대로 두되 {@code solvedCounts} 는 빈 목록이다.</b>
     *
     * <p>v2 는 티어별 누적 풀이 분포를 보관하지 않는다(D5). LinearSolve 가 기간 증분을 주므로 누적 스냅샷을 유지할 이유가 없어졌고, 그 결정의
     * 직접적인 결과다. 프론트 계약을 지키기 위해 필드와 타입은 유지한다 — 없앨지는 별도 판단이다.
     */
    public static MemberRatingInfoResponse from(RatingV2 rating, Integer seasonScore, Integer eventScore) {
        return new MemberRatingInfoResponse(
                rating.getTier().getLevel(),
                rating.getTotalScore(),
                rating.getDailyScore(),
                seasonScore,
                eventScore,
                List.of());
    }
}
