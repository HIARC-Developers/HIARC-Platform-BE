package com.hiarc.hiarc.global.linearsolve.dto;

import java.util.List;

/**
 * 스터디원 동기화 응답. 명세서 §4.4.
 *
 * <p><b>명세 공백</b>: 요청과 마찬가지로 응답 스키마도 제시되지 않았다. 문서 본문이 "{@code unknown_handles}(또는 별도 {@code
 * conflict_handles})로 반환된다"고 적었으므로 두 필드를 모두 두었다 — 실제로 내려오지 않는 쪽은 null 로 남는다.
 *
 * @param unknownHandles 가입되지 않은 핸들
 * @param conflictHandles 이미 다른 팀에 소속되어 추가할 수 없는 핸들
 */
public record SyncStudyMembersResponse(
        List<CreatedGroup> groups, List<String> unknownHandles, List<String> conflictHandles) {}
