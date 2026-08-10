package com.hiarc.hiarc.global.linearsolve.dto;

import java.util.List;

/**
 * 스터디원·조 편성 동기화 요청. 명세서 §4.4 — {@code PUT /studies/{id}/members}.
 *
 * <p><b>전체 동기화(full sync) 시맨틱이다.</b> 보낸 명단이 최종 상태가 되며 빠진 사람은 스터디에서 제외된다 — 실수로 일부만 보내면 나머지 인원이 빠지므로 <b>항상 전체
 * 명단</b>을 보낼 것.
 *
 * <p><b>명세 공백</b>: 문서는 이 엔드포인트의 시맨틱만 설명하고 요청 바디 스키마를 제시하지 않는다. {@code POST /studies} 의 {@code groups} 배열과
 * 같은 형태로 가정했다 — 확정되면 교정하고 LinearSolve 에 확인할 것.
 */
public record SyncStudyMembersRequest(List<StudyGroupPayload> groups) {}
