package com.hiarc.hiarc.global.solvedac;

import java.time.Instant;

/**
 * 활동 피드 이벤트 하나.
 *
 * @param id 이벤트 ID. 시간순으로 단조 증가하는지는 실측 대상이다
 * @param occurredAt 이벤트 시각
 * @param problem {@link Type#SOLVED}·{@link Type#UNSOLVED} 일 때만 옮기고 그 밖의 유형이면 {@code null} 이다. SOLVED·UNSOLVED 라도
 *     solved.ac 가 {@code null} 을 보내면(명세가 허용한다) {@code null} 이다 — 점수를 매기지 않고 커서만 옮긴다
 */
public record SolvedAcFeedEvent(long id, Type type, Instant occurredAt, SolvedAcProblem problem) {

    /** solved.ac 의 이벤트 유형. 명세에 없는 값이 오면 {@link #UNKNOWN} 으로 받는다 — 레이팅은 SOLVED·UNSOLVED 만 쓴다. */
    public enum Type {
        SOLVED("solved"),
        UNSOLVED("unsolved"),
        VOTE("vote"),
        RATING("rating"),
        TIER("tier"),
        SOLVED_MILESTONE("solvedMilestone"),
        VOTE_MILESTONE("voteMilestone"),
        UNKNOWN(null);

        private final String wireValue;

        Type(String wireValue) {
            this.wireValue = wireValue;
        }

        static Type fromWire(String value) {
            for (Type type : values()) {
                if (type.wireValue != null && type.wireValue.equals(value)) {
                    return type;
                }
            }
            return UNKNOWN;
        }

        /** 문제를 반드시 싣는 유형인가. */
        boolean carriesProblem() {
            return this == SOLVED || this == UNSOLVED;
        }
    }
}
