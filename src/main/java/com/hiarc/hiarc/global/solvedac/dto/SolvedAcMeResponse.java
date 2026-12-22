package com.hiarc.hiarc.global.solvedac.dto;

/** 필수 필드 검증은 {@code SolvedAcFacade} 담당. {@code long} 이면 빠진 값이 0 으로 숨으므로 래퍼 타입 사용 */
public record SolvedAcMeResponse(Long id, String handle) {}
