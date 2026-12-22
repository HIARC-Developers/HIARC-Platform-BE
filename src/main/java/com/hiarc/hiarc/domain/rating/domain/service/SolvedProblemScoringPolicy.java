package com.hiarc.hiarc.domain.rating.domain.service;

import com.hiarc.hiarc.domain.rating.domain.Event;
import com.hiarc.hiarc.domain.rating.domain.EventScoreV3;
import com.hiarc.hiarc.domain.rating.domain.RatingV3;
import com.hiarc.hiarc.domain.rating.domain.SeasonScoreV3;
import com.hiarc.hiarc.domain.rating.domain.SolvedActivity;
import com.hiarc.hiarc.domain.rating.domain.SolvedProblemKey;
import com.hiarc.hiarc.domain.rating.domain.SolvedProblemV3;
import com.hiarc.hiarc.domain.rating.domain.Tier;
import com.hiarc.hiarc.global.common.annotation.DomainService;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * 새로 푼 문제의 점수(난이도의 티어 레이팅 × 진행 중 이벤트 배율)를 이벤트 점수, 시즌 점수, 레이팅에 똑같이 더하는 정책.
 * 시즌과 이벤트는 풀이 시각이 아닌 반영 시각 기준으로 호출자가 선택하며, 원장 조회와 저장도 호출자 담당
 */
@DomainService
public class SolvedProblemScoringPolicy {

    /**
     * {@code solved} 는 원장에 없는 문제만 점수를 더하고, 이번 묶음 안에 두 번 나와도 한 번만 반영. {@code unsolved} 는
     * 취소 시각만 남기고 점수는 빼지 않으며, 원장에 없는 문제(반영 하한보다 먼저 푼 문제)면 건너뜀
     *
     * @param seasonScore 시즌이 진행 중이 아니면 {@code null}
     * @param eventScore 이벤트가 진행 중이 아니면 {@code null}
     * @param activities 오래된 것부터 정렬한 이벤트
     * @param ledger 이번 이벤트들이 가리키는 문제 중 원장에 이미 있는 행
     */
    public Result apply(
            RatingV3 rating,
            SeasonScoreV3 seasonScore,
            EventScoreV3 eventScore,
            List<SolvedActivity> activities,
            Collection<SolvedProblemV3> ledger) {
        Map<SolvedProblemKey, SolvedProblemV3> rows = new HashMap<>();
        ledger.forEach(row -> rows.put(row.problemKey(), row));
        int multiplier = eventScore == null ? 1 : multiplierOf(eventScore.getEvent());

        List<SolvedProblemV3> recorded = new ArrayList<>();
        int pointsAdded = 0;
        for (SolvedActivity activity : activities) {
            SolvedProblemV3 row = rows.get(activity.problemKey());
            switch (activity.kind()) {
                case SOLVED -> {
                    if (row != null) {
                        row.markSolvedAgain(activity.occurredAt());
                        continue;
                    }
                    int points = Tier.getTier(activity.level()).getTierRating() * multiplier;
                    SolvedProblemV3 created = SolvedProblemV3.record(rating.getMember(), activity, points);
                    rows.put(created.problemKey(), created);
                    recorded.add(created);
                    distribute(rating, seasonScore, eventScore, points);
                    pointsAdded += points;
                }
                case UNSOLVED -> {
                    if (row != null) {
                        row.markUnsolved(activity.occurredAt());
                    }
                }
            }
        }
        return new Result(List.copyOf(recorded), pointsAdded);
    }

    private void distribute(RatingV3 rating, SeasonScoreV3 seasonScore, EventScoreV3 eventScore, int points) {
        if (eventScore != null) {
            eventScore.increaseScore(points);
        }
        if (seasonScore != null) {
            seasonScore.increaseScore(points);
        }
        rating.increaseScore(points);
    }

    /** 컬럼이 null 을 허용하므로 배율이 비어 있으면 1로 처리 */
    private int multiplierOf(Event event) {
        Integer multiplier = event.getScoreMultiplier();
        return multiplier == null ? 1 : multiplier;
    }

    /**
     * @param recorded 원장에 새로 넣을 행. 저장은 호출자 담당
     * @param pointsAdded 이번에 더한 점수(배율 포함)
     */
    public record Result(List<SolvedProblemV3> recorded, int pointsAdded) {}
}
