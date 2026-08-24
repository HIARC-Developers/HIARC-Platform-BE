package com.hiarc.hiarc.global.linearsolve.dto;

/**
 * 팀 가입 응답. 명세서 §3.6.
 *
 * <p>본문의 {@code user} 는 담지 않는다 — 쓰지 않고 명세에도 형태가 상세하지 않다. 매퍼가 모르는 필드를 무시하므로 역직렬화에는 영향이 없다.
 *
 * @param created 신규 가입이면 true({@code 201}), 이미 팀원이라 무변경 성공이면 false({@code 200}).
 * @param teamMemberCount 가입 후 팀 인원. 부가 정보라 스키마 검증 대상이 아니다.
 */
public record JoinTeamResponse(Boolean created, Integer teamMemberCount) {}
