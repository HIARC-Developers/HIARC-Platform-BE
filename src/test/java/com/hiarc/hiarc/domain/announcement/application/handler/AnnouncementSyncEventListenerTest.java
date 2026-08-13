package com.hiarc.hiarc.domain.announcement.application.handler;

import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;

import com.hiarc.hiarc.domain.announcement.application.AnnouncementSyncService;
import com.hiarc.hiarc.domain.announcement.domain.event.AnnouncementSyncRequestedEvent;
import com.hiarc.hiarc.domain.announcement.domain.event.AnnouncementSyncRevokedEvent;
import com.hiarc.hiarc.global.common.apiPayload.code.status.ErrorStatus;
import com.hiarc.hiarc.global.common.exception.GeneralException;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

/** {@link AnnouncementSyncEventListener} 단위 테스트. */
@ExtendWith(MockitoExtension.class)
class AnnouncementSyncEventListenerTest {

    @Mock
    private AnnouncementSyncService announcementSyncService;

    @InjectMocks
    private AnnouncementSyncEventListener listener;

    @Test
    @DisplayName("Requested 이벤트는 sync 로 위임한다")
    void delegatesSync() {
        listener.handleAnnouncementSyncRequested(new AnnouncementSyncRequestedEvent(42L));

        verify(announcementSyncService).sync(42L);
    }

    @Test
    @DisplayName("Revoked 이벤트는 페이로드의 식별자 3개를 그대로 넘긴다")
    void delegatesRevoke() {
        listener.handleAnnouncementSyncRevoked(new AnnouncementSyncRevokedEvent(42L, "ls-study", "ls-notice"));

        verify(announcementSyncService).revoke(42L, "ls-study", "ls-notice");
    }

    @Test
    @DisplayName("같은 이벤트가 두 번 와도 그대로 두 번 위임한다 — upsert 가 멱등이라 결과가 같다")
    void isIdempotentByDelegation() {
        listener.handleAnnouncementSyncRequested(new AnnouncementSyncRequestedEvent(42L));
        listener.handleAnnouncementSyncRequested(new AnnouncementSyncRequestedEvent(42L));

        verify(announcementSyncService, times(2)).sync(42L);
    }

    @Test
    @DisplayName("예외를 삼키지 않는다 — 던져야 event_publication 에 미완료로 남아 재시도된다")
    void doesNotSwallowExceptions() {
        doThrow(new GeneralException(ErrorStatus.LINEARSOLVE_RATE_LIMITED))
                .when(announcementSyncService)
                .sync(42L);

        assertThatThrownBy(() -> listener.handleAnnouncementSyncRequested(new AnnouncementSyncRequestedEvent(42L)))
                .isInstanceOf(GeneralException.class);
    }

    @Test
    @DisplayName("회수 실패도 삼키지 않는다")
    void doesNotSwallowRevokeExceptions() {
        doThrow(new GeneralException(ErrorStatus.LINEARSOLVE_API_ERROR))
                .when(announcementSyncService)
                .revoke(42L, "ls-study", "ls-notice");

        assertThatThrownBy(() -> listener.handleAnnouncementSyncRevoked(
                        new AnnouncementSyncRevokedEvent(42L, "ls-study", "ls-notice")))
                .isInstanceOf(GeneralException.class);
    }
}
