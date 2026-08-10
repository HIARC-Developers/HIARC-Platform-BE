package com.hiarc.hiarc.global.linearsolve.dto;

import java.util.List;

/**
 * 스터디 조 1개. 명세서 §4.4.
 *
 * @param externalId 하이아크 측 조 ID. 응답의 {@link CreatedGroup#externalId()} 와 대응된다.
 */
public record StudyGroupPayload(String externalId, String title, List<StudyMemberPayload> members) {}
