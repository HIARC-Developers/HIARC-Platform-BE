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
     * <b>필드 구성은 그대로 두되 {@code solvedCounts} 는 빈 목록이다.</b>
     *
     * <p>레이팅은 티어별 누적 풀이 분포를 보관하지 않는다. 풀이는 문제 단위 원장({@code solved_problem_v3})에 남는다. 프론트 계약을 지키기 위해
     * 필드와 타입은 유지한다. 없앨지는 별도 판단이다.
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
