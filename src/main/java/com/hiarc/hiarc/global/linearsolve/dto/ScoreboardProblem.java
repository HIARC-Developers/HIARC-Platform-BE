package com.hiarc.hiarc.global.linearsolve.dto;

/**
 * 스코어보드의 문제. 명세서 §4.3.
 *
 * <p><b>{@code boj_id} 는 응답에 없다</b>(2차 회신에서 제외 확정). 문제 매칭·중복 판정은 항상 존재하는 {@code id}(UUID)를 기준으로 한다 — BOJ 번호에
 * 의존하는 기존 로직은 이 계층으로 이식할 수 없다.
 *
 * @param alias 스코어보드 표시용 짧은 이름(예: {@code "A"}).
 */
public record ScoreboardProblem(String id, String slug, String title, String alias) {}
