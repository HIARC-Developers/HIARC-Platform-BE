package com.hiarc.hiarc.domain.rating.domain;

/**
 * 풀이 원장에서 한 문제를 가리키는 키. {@code solved_problem_v3} 의 유니크 키 {@code (member_v3_id, problem_id, sub_id)} 에서 회원을
 * 뺀 부분이다.
 *
 * @param problemId solved.ac 문제 id. BOJ 문제 번호가 아니다
 * @param subId 하위 문제 구분. 없으면 빈 문자열
 */
public record SolvedProblemKey(int problemId, String subId) {

    public SolvedProblemKey {
        subId = subId == null ? "" : subId;
    }
}
