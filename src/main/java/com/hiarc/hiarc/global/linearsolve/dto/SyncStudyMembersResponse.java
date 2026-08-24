package com.hiarc.hiarc.global.linearsolve.dto;

import java.util.List;

/**
 * 스터디원 동기화 응답. 명세서 §4.4 (v0.5.2 §3.4).
 *
 * <p>스킵된 핸들은 <b>전체를 실패시키지 않는다</b> — 나머지는 정상 처리되므로 호출부가 반드시 로그로 드러내야 한다. 스킵된 사람의 기존 스터디 소속은
 * 지워지지 않고 보존된다.
 *
 * @param unknownHandles 가입되지 않았거나 팀 밖이라 추가되지 못한 핸들
 * @param ambiguousHandles 대소문자 변형 계정이 여럿이라 한 사람으로 특정할 수 없는 핸들
 */
public record SyncStudyMembersResponse(
        List<CreatedGroup> groups, List<String> unknownHandles, List<String> ambiguousHandles) {}
