package com.hiarc.hiarc.global.solvedac.dto;

import java.util.List;

/**
 * 활동 피드 한 페이지(최신순)
 *
 * @param nextCursor 다음 페이지를 받을 때 {@code before} 로 넘기는 값. 마지막 페이지면 {@code null}
 */
public record SolvedAcActivityFeedResponse(List<Event> events, String nextCursor) {

    /**
     * 피드 이벤트 하나. {@code reason}·{@code milestone}·{@code payload}·{@code moment} 는 쓰지 않아 받지 않는다.
     *
     * @param type {@code solved}, {@code unsolved}, {@code vote}, {@code rating}, {@code tier}, {@code
     *     solvedMilestone}, {@code voteMilestone}
     * @param occurredAt 시각 문자열. 시간대 표기는 실측 대상이다
     * @param problem 문제와 관계없는 이벤트면 {@code null}
     */
    public record Event(Long id, String type, String occurredAt, Problem problem) {}

    /**
     * {@code titles}·{@code userStatus}·{@code effectiveVoteCount}·{@code isStandard} 는 받지 않음
     *
     * @param problemId solved.ac 의 문제 ID. BOJ 문제 번호는 {@code judgeIds} 에 있음
     * @param level 0~30
     */
    public record Problem(
            Integer problemId, String subId, List<JudgeId> judgeIds, Integer level, Boolean givesNoRating) {}

    /** 저지별 문제 번호. BOJ 문제 번호는 BOJ 의 {@code ojId} 항목의 {@code problemId} */
    public record JudgeId(String ojId, String problemId, String subId) {}
}
