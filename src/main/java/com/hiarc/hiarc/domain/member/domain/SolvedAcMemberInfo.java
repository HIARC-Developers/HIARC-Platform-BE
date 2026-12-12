package com.hiarc.hiarc.domain.member.domain;

/**
 * solved.ac 로그인으로 확인한 회원 식별 정보. {@code GET /api/v4/me} 의 {@code id} 와 {@code handle} 이다.
 *
 * <p>{@code solvedAcUserId} 는 바뀌지 않는 신원 키이고 {@code handle} 은 바뀔 수 있는 표시·조회용 값이다. 엔티티와 도메인 서비스가 Spring
 * Security 타입({@code OAuth2User})에 의존하지 않도록 이 record 를 경계로 쓴다.
 */
public record SolvedAcMemberInfo(long solvedAcUserId, String handle) {}
