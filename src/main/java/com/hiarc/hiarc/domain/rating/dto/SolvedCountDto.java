package com.hiarc.hiarc.domain.rating.dto;

/**
 * 티어별 푼 문제 수.
 *
 * <p><b>레이팅 v2 에서는 채워지지 않는다.</b> 티어별 누적 분포를 보관하지 않기로 했고(D5), 이를 만들던 {@code Solved} VO 도 삭제됐다.
 * 응답의 필드와 타입을 유지해 프론트 계약을 지키기 위해 레코드만 남긴다 — 필드를 없앨지는 별도 판단이다.
 */
public record SolvedCountDto(Integer tier, Integer solvedCount) {}
