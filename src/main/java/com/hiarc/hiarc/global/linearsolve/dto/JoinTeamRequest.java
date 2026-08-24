package com.hiarc.hiarc.global.linearsolve.dto;

/**
 * 팀 가입 요청. 명세서 §3.6 — {@code POST /team/members/}.
 *
 * <p><b>{@code handle} 필드를 두지 않는다.</b> 명세는 {@code sub} 와 {@code handle} 중 <b>정확히 하나</b>만 받고 둘 다 실리면
 * {@code 422 invalid_request} 다. 필드를 두면 결과가 "null 을 직렬화하는가"에 좌우되므로, 아예 표현할 수 없게 만든다.
 *
 * @param sub OIDC 로그인 세션에서 얻은 LinearSolve 사용자 식별자({@code Member.oauthId}, {@code oauthProvider ==
 *     LINEARSOLVE} 일 때만). 사용자 입력값을 그대로 넘기면 엉뚱한 사람이 팀에 편입된다 — 명세서 §3.6 의 경고다.
 */
public record JoinTeamRequest(String sub) {}
