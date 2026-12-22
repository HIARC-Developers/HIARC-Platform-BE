package com.hiarc.hiarc.domain.rating.dto;

/**
 * 티어별 푼 문제 수. 레이팅은 티어별 누적 분포를 보관하지 않아 채워지지 않음.
 * 프론트 계약 유지를 위해 응답의 필드와 타입만 존치하며, 필드를 없앨지는 별도 판단
 */
public record SolvedCountDto(Integer tier, Integer solvedCount) {}
