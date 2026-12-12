package com.hiarc.hiarc.global.solvedac;

import java.util.List;

/**
 * 피드 이벤트의 문제.
 *
 * @param problemId solved.ac 의 문제 ID
 * @param subId 부분 문제 구분. 없으면 빈 문자열
 * @param level 0 Unrated, 1~30 Bronze V~Ruby I
 * @param judgeIds 저지별 문제 번호. BOJ 문제 번호는 BOJ {@code ojId} 항목의 {@code problemId} 다
 */
public record SolvedAcProblem(int problemId, String subId, int level, boolean givesNoRating, List<JudgeId> judgeIds) {

    public SolvedAcProblem {
        judgeIds = List.copyOf(judgeIds);
    }

    /** 저지 하나의 문제 번호. solved.ac 가 문자열로 준다. */
    public record JudgeId(String ojId, String problemId, String subId) {}
}
