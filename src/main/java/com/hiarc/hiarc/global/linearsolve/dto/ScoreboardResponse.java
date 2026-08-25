package com.hiarc.hiarc.global.linearsolve.dto;

import java.time.OffsetDateTime;
import java.util.List;
import java.util.Map;

/**
 * 과제 스코어보드. 명세서 §4.3 — {@code GET /assignments/{id}/scoreboard}.
 *
 * <p>필수·선택 두 문제셋은 <b>과제 2건을 각각 조회</b>한다. 한 번의 호출로 둘을 받는 형태가 아니다.
 *
 * @param users 키는 정규화된 핸들. 값의 {@code solvedProblems} 는 {@code problems[].id} 와 같은 키를 쓴다.
 */
public record ScoreboardResponse(
        String assignmentId,
        Integer totalProblems,
        List<ScoreboardProblem> problems,
        Map<String, ScoreboardUser> users,
        OffsetDateTime generatedAt) {}
