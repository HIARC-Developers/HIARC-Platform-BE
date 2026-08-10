package com.hiarc.hiarc.global.linearsolve.dto;

/**
 * 생성·갱신된 조. 명세서 §4.4.
 *
 * @param externalId 요청에 보낸 {@link StudyGroupPayload#externalId()} 가 그대로 되돌아온다.
 * @param groupId LinearSolve 가 부여한 조 ID.
 */
public record CreatedGroup(String externalId, String groupId, Integer memberCount) {}
