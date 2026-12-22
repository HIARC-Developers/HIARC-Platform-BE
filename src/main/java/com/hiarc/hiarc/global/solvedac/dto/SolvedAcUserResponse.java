package com.hiarc.hiarc.global.solvedac.dto;

/**
 * 쓰는 필드만 선언. 나머지 응답 필드(프로필 이미지, 소속, 메타데이터 등)는 무시
 *
 * @param tier 0~31. 명세상 {@code null} 이 올 수 있고 Unrated 를 의미
 */
public record SolvedAcUserResponse(Long id, String handle, Integer tier, Integer solvedCount) {}
