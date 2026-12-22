package com.hiarc.hiarc.global.solvedac;

/**
 * @param tier 0 Unrated, 1~30 Bronze V~Ruby I, 31 Master. solved.ac 가 {@code null} 을 주면 0
 * @param solvedCount 지금까지 푼 문제 수. 직전 값과 같으면 피드를 읽을 필요 없음
 */
public record SolvedAcUser(long id, String handle, int tier, int solvedCount) {}
