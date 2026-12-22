package com.hiarc.hiarc.domain.rating.dto.response;

import com.hiarc.hiarc.domain.rating.domain.RatingV3;
import com.hiarc.hiarc.domain.rating.dto.SolvedCountDto;
import java.util.List;

public record MemberRatingInfoResponse(
        Integer tier,
        Integer totalScore,
        Integer dailyScore,
        Integer currentSeasonScore,
        Integer currentEventScore,
        List<SolvedCountDto> solvedCounts) {

    /**
     * {@code solvedCounts} 는 항상 빈 목록. 티어별 누적 분포는 보관하지 않고 풀이는 원장({@code solved_problem_v3})에 저장.
     * 프론트 계약 유지를 위해 필드와 타입은 존치하며, 없앨지는 별도 판단
     */
    public static MemberRatingInfoResponse from(RatingV3 rating, Integer seasonScore, Integer eventScore) {
        return new MemberRatingInfoResponse(
                rating.getTier().getLevel(),
                rating.getTotalScore(),
                rating.getDailyScore(),
                seasonScore,
                eventScore,
                List.of());
    }
}
