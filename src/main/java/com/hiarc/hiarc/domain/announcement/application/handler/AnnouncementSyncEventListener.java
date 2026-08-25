package com.hiarc.hiarc.domain.announcement.application.handler;

import com.hiarc.hiarc.domain.announcement.application.AnnouncementSyncService;
import com.hiarc.hiarc.domain.announcement.domain.event.AnnouncementSyncRequestedEvent;
import com.hiarc.hiarc.domain.announcement.domain.event.AnnouncementSyncRevokedEvent;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.modulith.events.ApplicationModuleListener;
import org.springframework.stereotype.Component;

/**
 * 공지 변경을 LinearSolve 로 밀어내는 <b>외부 연동 리스너</b>.
 *
 * <p>이름이 {@code *EventListener} 인 것은 컨벤션이다 — 외부 시스템 연동은 {@code *EventListener}, 크로스 도메인
 * 내부 전파는 {@code *EventHandler}({@code .claude/EVENT.md}).
 *
 * <p><b>멱등성 근거</b>: {@code PUT .../notices/{external_id}} 는 우리 공지 id 를 멱등 키로 쓰므로 몇 번 다시 보내도
 * 같은 공지 하나로 수렴한다. {@code DELETE} 도 마찬가지로 반복이 안전하다.
 *
 * <p><b>예외를 삼키지 않는다.</b> 던져야 {@code event_publication} 에 미완료로 남아 {@code EventRetryManager} 가
 * 재시도한다. *
 * <p><b>재시도 판정은 이 리스너가 아니라 서비스가 한다</b>({@code LinearSolveRetryPolicy}). 여기서 잡아 삼키면
 * 서비스의 {@code @Transactional} 이 이미 트랜잭션을 rollback-only 로 표시한 뒤라, 정상 반환해도 커밋 시점에
 * {@code UnexpectedRollbackException} 이 터져 결국 재시도를 막지 못한다.
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class AnnouncementSyncEventListener {

    private final AnnouncementSyncService announcementSyncService;

    @ApplicationModuleListener
    public void handleAnnouncementSyncRequested(AnnouncementSyncRequestedEvent event) {
        log.debug("[AnnouncementSyncEventListener] 공지 {} 동기화를 시작합니다.", event.announcementId());
        announcementSyncService.sync(event.announcementId());
    }

    @ApplicationModuleListener
    public void handleAnnouncementSyncRevoked(AnnouncementSyncRevokedEvent event) {
        log.debug("[AnnouncementSyncEventListener] 삭제된 공지 {} 를 LinearSolve 에서 내립니다.", event.announcementId());
        announcementSyncService.revoke(event.announcementId(), event.linearSolveStudyId(), event.noticeId());
    }
}
