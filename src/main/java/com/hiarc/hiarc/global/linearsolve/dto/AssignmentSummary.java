package com.hiarc.hiarc.global.linearsolve.dto;

import java.time.OffsetDateTime;

/**
 * 과제·이벤트 요약. 명세서 §4.3.
 *
 * <p>{@code id} 는 스코어보드 엔드포인트의 {@code {id}} 와 같은 값이며, LinearSolve UI 의 URL 쿼리 파라미터에도 그대로 노출된다:
 *
 * <ul>
 *   <li>스터디 과제 — {@code /team/events?study=<studyId>&assignment=<assignmentId>}
 *   <li>팀 이벤트 — {@code /team/events?event=<eventId>}
 * </ul>
 *
 * 덕분에 기존 "URL 복사 → ID 추출" 플로우를 그대로 쓸 수 있다.
 *
 * @param kind 예: {@code "practice"}. 명세에 값 목록이 없어 문자열로 둔다.
 * @param status 예: {@code "running"}. 위와 같은 이유로 문자열.
 */
public record AssignmentSummary(
        String id,
        String title,
        String kind,
        String studyId,
        String status,
        OffsetDateTime startsAt,
        OffsetDateTime endsAt,
        Integer problemCount) {}
