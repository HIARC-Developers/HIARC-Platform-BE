package com.hiarc.hiarc.domain.announcement.domain.event;

/**
 * 공지가 만들어지거나 바뀌어 LinearSolve 동기화가 필요함을 알린다 — 페이로드는 ID만.
 *
 * <p>공개→비공개 전환도 이 이벤트로 들어온다. 리스너가 현재 상태로 대상 판정을 다시 하므로 "무엇이 어떻게 바뀌었는지" 를
 * 실어 보낼 필요가 없고, 대상에서 벗어난 것이 확인되면 그쪽에서 회수(delete)로 이어진다.
 */
public record AnnouncementSyncRequestedEvent(Long announcementId) {}
