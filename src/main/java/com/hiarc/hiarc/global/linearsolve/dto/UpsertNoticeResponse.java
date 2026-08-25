package com.hiarc.hiarc.global.linearsolve.dto;

import java.time.OffsetDateTime;

/**
 * 스터디 공지 동기화 응답. 명세서 §4.5.
 *
 * @param created 새로 만들어졌으면 true, 같은 {@code external_id} 로 갱신됐으면 false.
 * @param authorFallback 지정한 {@code author_handle} 이 팀 밖이거나 존재하지 않아 <b>팀 주인으로 대체</b>됐을 때의 사유. null 이 아니면
 *     클라이언트가 로그·알림으로 남겨야 한다.
 */
public record UpsertNoticeResponse(String noticeId, Boolean created, OffsetDateTime updatedAt, String authorFallback) {}
