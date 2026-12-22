package com.hiarc.hiarc.global.solvedac;

import java.util.List;

/**
 * @param problemId solved.ac 의 문제 ID
 * @param subId 부분 문제 구분. 없으면 빈 문자열
 * @param level 0 Unrated, 1~30 Bronze V~Ruby I
 * @param judgeIds 저지별 문제 번호. BOJ 문제 번호는 BOJ {@code ojId} 항목의 {@code problemId}
 */
public record SolvedAcProblem(int problemId, String subId, int level, boolean givesNoRating, List<JudgeId> judgeIds) {

    public SolvedAcProblem {
        judgeIds = List.copyOf(judgeIds);
    }

    /** 저지 하나의 문제 번호. solved.ac 가 주는 문자열 그대로 보관 */
    public record JudgeId(String ojId, String problemId, String subId) {}
}
