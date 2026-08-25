package com.hiarc.hiarc.global.linearsolve.dto;

import java.util.List;

/**
 * 스터디 생성 응답. 명세서 §4.4 (v0.5.2 §3.4).
 *
 * <p>상태 코드는 <b>생성 시 201, 갱신 시 200</b> 이다. 재호출은 비파괴라 명단에 없는 기존 스터디원을 지우지 않는다.
 *
 * @param created 새로 만들어졌으면 true, 기존 {@code external_id} 를 갱신했으면 false.
 * @param unknownHandles 가입되지 않았거나 팀 밖이라 추가되지 못한 핸들. 나머지는 정상 처리되므로 <b>삼키지 말고 반드시 처리</b>할 것.
 * @param ambiguousHandles 대소문자 변형 계정이 여럿이라 한 사람으로 특정할 수 없는 핸들. 위와 같이 반드시 처리할 것.
 */
public record CreateStudyResponse(
        String studyId,
        Boolean created,
        List<CreatedGroup> groups,
        List<String> unknownHandles,
        List<String> ambiguousHandles) {}
