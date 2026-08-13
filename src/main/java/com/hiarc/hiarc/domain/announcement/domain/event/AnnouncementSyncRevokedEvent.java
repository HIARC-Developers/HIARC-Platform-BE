package com.hiarc.hiarc.domain.announcement.domain.event;

/**
 * 공지가 삭제돼 LinearSolve 에서도 내려야 함을 알린다.
 *
 * <p><b>이 이벤트만 식별자를 셋 담는다.</b> 리스너가 도는 시점(발행 트랜잭션 커밋 후)에는 공지 엔티티가 이미 없어
 * 다시 읽을 수 없기 때문이다. {@code linearSolveStudyId} 는 삭제 경로를 만들고, {@code noticeId} 는 애초에 올라간
 * 적이 있는지를 가른다. 엔티티가 아니라 <b>식별자만</b> 담으므로 ID-only 컨벤션에 어긋나지 않는다.
 *
 * <p>둘 중 하나라도 비어 있으면 올라간 적이 없는 공지이므로 리스너가 아무것도 하지 않는다.
 */
public record AnnouncementSyncRevokedEvent(Long announcementId, String linearSolveStudyId, String noticeId) {}
