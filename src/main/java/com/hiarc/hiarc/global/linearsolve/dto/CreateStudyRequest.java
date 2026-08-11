package com.hiarc.hiarc.global.linearsolve.dto;

import java.util.List;

/**
 * 스터디 생성 요청. 명세서 §4.4 — {@code POST /studies}.
 *
 * @param externalId 하이아크 측 스터디 ID이자 <b>멱등 키</b>. 같은 값으로 다시 호출하면 새로 만들지 않고 갱신하므로 재시도해도 중복 생성되지 않는다.
 */
public record CreateStudyRequest(
        String externalId, String title, String descriptionMd, List<StudyGroupPayload> groups) {}
