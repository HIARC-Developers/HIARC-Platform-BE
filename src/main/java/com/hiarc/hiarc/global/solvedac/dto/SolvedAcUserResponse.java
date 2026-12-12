package com.hiarc.hiarc.global.solvedac.dto;

/**
 * {@code GET /api/v4/users/{handle}} 응답 중 쓰는 필드만 받는다. 나머지(프로필 이미지, 소속, 메타데이터 등)는 무시된다.
 *
 * @param tier 0~31. solved.ac 명세상 {@code null} 이 올 수 있고 Unrated 를 뜻한다
 */
public record SolvedAcUserResponse(Long id, String handle, Integer tier, Integer solvedCount) {}
