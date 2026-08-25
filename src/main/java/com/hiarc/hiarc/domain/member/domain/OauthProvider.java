package com.hiarc.hiarc.domain.member.domain;

/**
 * 회원의 OAuth/OIDC 신원 발급처.
 *
 * <p>{@code GOOGLE} 은 LinearSolve OIDC 전환 이전에 가입한 레거시 계정이며, 핸들이 일치하는 경우에 한해 단 한 번 {@code LINEARSOLVE} 로
 * 재바인딩된다. 이후에는 재바인딩이 거부되므로 이 값이 마이그레이션 안전장치 역할을 한다.
 */
public enum OauthProvider {
    GOOGLE,
    LINEARSOLVE
}
