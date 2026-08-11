package com.hiarc.hiarc.global.linearsolve.dto;

import java.util.List;

/**
 * 스코어보드의 사용자별 결과. 명세서 §4.3.
 *
 * @param solvedProblems 푼 문제의 {@code id} 목록 — {@link ScoreboardProblem#id()} 와 같은 키다.
 */
public record ScoreboardUser(List<String> solvedProblems, Integer solvedCount) {}
