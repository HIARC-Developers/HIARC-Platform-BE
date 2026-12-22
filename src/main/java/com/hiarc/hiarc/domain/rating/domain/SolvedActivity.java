package com.hiarc.hiarc.domain.rating.domain;

import java.time.OffsetDateTime;

/**
 * 점수에 반영할 풀이 피드 이벤트. {@code solved}·{@code unsolved} 중 문제가 실린 것만 변환하며,
 * 도메인 규칙이 solved.ac 클라이언트 타입에 묶이지 않도록 하는 경계
 *
 * @param level 그때의 문제 난이도(0~30). 원장에 고정하고 나중에 바뀌어도 재계산하지 않음
 * @param bojProblemId BOJ 에 없는 문제면 {@code null}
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

    /** Master(31)는 사용자 티어에만 있고 문제 난이도에는 없음 */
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
