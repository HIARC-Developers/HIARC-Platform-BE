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
 * 풀이 피드 이벤트를 원장과 점수에 반영하는 정책. 레이팅, 시즌 점수, 이벤트 점수, 풀이 원장 네 애그리거트를 함께 본다.
 *
 * <p>규칙은 v2 를 옮겼다. 새로 푼 문제 하나의 점수는 문제 난이도의 티어 레이팅이고, 진행 중인 이벤트가 있으면 그 배율을 곱한다. 곱한 값을 이벤트
 * 점수, 시즌 점수, 레이팅(총점과 일일 점수)에 같이 더한다. 시즌과 이벤트는 반영하는 시각 기준으로 호출자가 고른다. 풀이 시각 기준이 아니다.
 *
 * <p>저장소를 받지 않는다. 호출자가 이번에 반영할 문제들의 원장 행을 한 번에 읽어 넘기고, 이 정책이 새로 만든 행을 돌려받아 저장한다.
 */
@DomainService
public class SolvedProblemScoringPolicy {

    /**
     * 이벤트를 오래된 것부터 반영한다.
     *
     * <ul>
     *   <li>{@code solved}: 원장에 없는 문제면 행을 만들고 점수를 더한다. 이미 있는 문제면 점수를 더하지 않는다. 같은 문제가 이번 묶음 안에 두 번
     *       나와도 한 번만 더한다.
     *   <li>{@code unsolved}: 원장에 있는 문제면 취소 시각만 남긴다. 점수는 빼지 않는다. 원장에 없는 문제(반영 하한보다 먼저 푼 문제)는 건너뛴다.
     * </ul>
     *
     * @param seasonScore 진행 중인 시즌의 이 학회원 점수. 시즌이 아니면 {@code null}
     * @param eventScore 진행 중인 이벤트의 이 학회원 점수. 이벤트가 아니면 {@code null}
     * @param activities 오래된 것부터 정렬한 이벤트
     * @param ledger 이번 이벤트들이 가리키는 문제 중 원장에 이미 있는 행
     * @return 새로 만든 원장 행과 더한 점수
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

    /** 배율이 비어 있는 이벤트는 배율 1 로 본다. 관리자 API 가 만들 때 값을 받지만 컬럼은 null 을 허용한다. */
    private int multiplierOf(Event event) {
        Integer multiplier = event.getScoreMultiplier();
        return multiplier == null ? 1 : multiplier;
    }

    /**
     * @param recorded 원장에 새로 넣을 행. 호출자가 저장한다
     * @param pointsAdded 이번에 더한 점수(배율 포함)
     */
    public record Result(List<SolvedProblemV3> recorded, int pointsAdded) {}
}
