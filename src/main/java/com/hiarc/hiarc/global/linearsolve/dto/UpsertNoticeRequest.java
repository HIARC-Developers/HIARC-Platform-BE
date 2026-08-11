package com.hiarc.hiarc.global.linearsolve.dto;

/**
 * 스터디 공지 동기화 요청. 명세서 §4.5 — {@code PUT /studies/{id}/notices/{external_id}}.
 *
 * <p>공지 <b>원본은 하이아크가 갖고</b> LinearSolve 에는 읽기 전용으로 밀어넣는 구조다. 목록·단건 조회 API 는 없다.
 *
 * @param authorHandle 작성자의 LinearSolve 핸들(선택). 생략하면 팀 주인이 작성자가 된다. 팀 밖 계정이거나 없는 핸들이면 공지를 거부하지 않고 팀 주인으로
 *     대체한 뒤 응답의 {@link UpsertNoticeResponse#authorFallback()} 에 사유를 담아 알려준다.
 * @param sourceUrl 하이아크 원본 공지 URL.
 */
public record UpsertNoticeRequest(
        String title, String bodyMd, String authorHandle, Boolean isPinned, String sourceUrl) {}
