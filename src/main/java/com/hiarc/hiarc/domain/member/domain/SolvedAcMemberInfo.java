package com.hiarc.hiarc.domain.member.domain;

/**
 * {@code GET /api/v4/me} 의 {@code id}(바뀌지 않는 신원 키)와 {@code handle}(바뀔 수 있는 표시·조회용 값).
 * 엔티티와 도메인 서비스가 Spring Security 타입({@code OAuth2User})에 의존하지 않도록 두는 경계
 */
public record SolvedAcMemberInfo(long solvedAcUserId, String handle) {}
