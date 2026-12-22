package com.hiarc.hiarc.global.solvedac;

import java.time.Instant;

/**
 * @param id 이벤트 ID. 시간순으로 단조 증가하는지는 실측 대상
 * @param problem {@link Type#SOLVED}·{@link Type#UNSOLVED} 에만 존재. 두 유형도 solved.ac 가 보낸 값에 따라 {@code null} 가능
 */
public record SolvedAcFeedEvent(long id, Type type, Instant occurredAt, SolvedAcProblem problem) {

    /** 명세에 없는 값은 {@link #UNKNOWN} 으로 처리. 레이팅은 SOLVED·UNSOLVED 만 사용 */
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
