package com.hiarc.hiarc.global.solvedac.dto;

/**
 * {@code GET /api/v4/me} 응답. {@code id} 는 계정 고유 값이라 바뀌지 않고 {@code handle} 은 바뀔 수 있다.
 *
 * <p>필수 필드 검증은 {@code SolvedAcFacade} 가 한다. 그래서 래퍼 타입으로 받는다 — {@code long} 이면 빠진 값이 0 으로 숨는다.
 */
public record SolvedAcMeResponse(Long id, String handle) {}
