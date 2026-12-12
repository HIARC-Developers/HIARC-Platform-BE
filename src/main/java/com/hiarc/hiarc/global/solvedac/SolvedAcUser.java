package com.hiarc.hiarc.global.solvedac;

/**
 * solved.ac 공개 프로필 중 레이팅이 쓰는 값.
 *
 * @param tier 0 Unrated, 1~30 Bronze V~Ruby I, 31 Master. solved.ac 가 {@code null} 을 주면 0 이다
 * @param solvedCount 지금까지 푼 문제 수. 직전 값과 같으면 피드를 읽지 않아도 된다
 */
public record SolvedAcUser(long id, String handle, int tier, int solvedCount) {}
