package com.hiarc.hiarc.global.linearsolve.dto;

/**
 * LinearSolve 티어. 명세서 §4.1 · §5.
 *
 * <p><b>BOJ 티어가 아니다.</b> LinearSolve 자체 레이팅(0~4000)을 solved.ac 라벨 체계로 환산한 값이라 같은 사람의 BOJ 티어와 다를 수 있다 — UI 표기에서
 * "BOJ 티어"로 오해되지 않게 할 것.
 *
 * <p>정렬·비교는 {@code level}(1~30), 표시는 {@code label}. {@code rating} 은 §4.2 의 티어별 분해 응답에는 담기지 않으므로 null 일 수 있다.
 */
public record PartnerTierDto(Integer level, String label, Integer rating) {}
