package com.hiarc.hiarc.global.linearsolve.dto;

import java.util.List;

/**
 * 한 사용자의 기간 내 풀이 집계. 명세서 §4.2.
 *
 * @param totalSolved 이 기간에 <b>처음</b> 푼 문제 수
 * @param problemStats 티어별 분해. 요청에서 {@code breakdown} 을 생략하면 비어 있다.
 */
public record UserSolvedStats(Integer totalSolved, List<ProblemTierStat> problemStats) {}
