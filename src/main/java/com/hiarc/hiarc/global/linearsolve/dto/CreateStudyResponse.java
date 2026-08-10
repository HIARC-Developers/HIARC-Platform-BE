package com.hiarc.hiarc.global.linearsolve.dto;

import java.util.List;

/**
 * 스터디 생성 응답. 명세서 §4.4.
 *
 * @param created 새로 만들어졌으면 true, 기존 {@code external_id} 를 갱신했으면 false.
 * @param unknownHandles 가입되지 않았거나 다른 팀 소속이라 추가되지 못한 핸들. 나머지는 정상 처리되므로 <b>삼키지 말고 반드시 처리</b>할 것.
 */
public record CreateStudyResponse(
        String studyId, Boolean created, List<CreatedGroup> groups, List<String> unknownHandles) {}
