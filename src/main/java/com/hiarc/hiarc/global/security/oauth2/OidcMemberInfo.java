package com.hiarc.hiarc.global.security.oauth2;

/**
 * OIDC id_token 에서 추출한 회원 식별 정보.
 *
 * <p>{@code sub} 는 LinearSolve 내부 사용자 ID 로 불변이며 1차 키다. {@code handle} 은 표시·매칭용으로만 쓰고 식별자로 삼지 않는다.
 * 엔티티가 Spring Security 타입에 의존하지 않도록 {@code OAuth2User} 대신 이 record 를 경계로 사용한다.
 */
public record OidcMemberInfo(String sub, String handle) {}
