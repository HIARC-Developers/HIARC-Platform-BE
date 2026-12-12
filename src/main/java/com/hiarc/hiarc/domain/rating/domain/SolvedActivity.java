package com.hiarc.hiarc.domain.rating.domain;

import java.time.OffsetDateTime;

/**
 * 점수에 반영할 풀이 피드 이벤트 하나. solved.ac 피드의 {@code solved}·{@code unsolved} 이벤트 중 문제가 실린 것만 옮긴다.
 *
 * <p>도메인 규칙이 solved.ac 클라이언트 타입에 묶이지 않도록 이 record 를 경계로 쓴다. 옮기는 일은 갱신 큐가 한다.
 *
 * @param eventId 피드 이벤트 id
 * @param occurredAt 이벤트 시각
 * @param level 그때의 문제 난이도(0~30). 원장에 고정하고 나중에 바뀌어도 다시 계산하지 않는다
 * @param bojProblemId BOJ 문제 번호. BOJ 에 없는 문제면 {@code null}
 */
public record SolvedActivity(
        Kind kind,
        long eventId,
        OffsetDateTime occurredAt,
        int problemId,
        String subId,
        int level,
        boolean givesNoRating,
        Integer bojProblemId) {

    /** 문제 난이도 최대값. 사용자 티어에만 있는 Master(31)는 문제 난이도에 없다. */
    private static final int MAX_PROBLEM_LEVEL = Tier.RUBY_1.getLevel();

    public SolvedActivity {
        if (kind == null || occurredAt == null) {
            throw new IllegalArgumentException("kind·occurredAt 은 비울 수 없다");
        }
        if (level < 0 || level > MAX_PROBLEM_LEVEL) {
            throw new IllegalArgumentException("문제 난이도는 0~30 이다: " + level);
        }
        subId = subId == null ? "" : subId;
    }

    public SolvedProblemKey problemKey() {
        return new SolvedProblemKey(problemId, subId);
    }

    public enum Kind {
        SOLVED,
        UNSOLVED
    }
}
