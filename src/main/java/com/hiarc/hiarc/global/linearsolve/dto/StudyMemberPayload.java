package com.hiarc.hiarc.global.linearsolve.dto;

/**
 * 스터디원 1명. 명세서 §4.4.
 *
 * <p>스터디원으로 넣으려면 그 사용자가 <b>먼저 HI-ARC 팀 구성원</b>이어야 한다. LinearSolve 는 한 사용자가 팀 하나에만 속할 수 있어, 이미 다른 팀에 있는 계정은
 * 추가되지 않고 {@code unknown_handles} / {@code conflict_handles} 로 돌아온다.
 *
 * @param role {@code "leader"} 또는 {@code "member"} — {@link #LEADER}, {@link #MEMBER} 참고.
 */
public record StudyMemberPayload(String handle, String role) {

    public static final String LEADER = "leader";
    public static final String MEMBER = "member";

    public static StudyMemberPayload leader(String handle) {
        return new StudyMemberPayload(handle, LEADER);
    }

    public static StudyMemberPayload member(String handle) {
        return new StudyMemberPayload(handle, MEMBER);
    }
}
