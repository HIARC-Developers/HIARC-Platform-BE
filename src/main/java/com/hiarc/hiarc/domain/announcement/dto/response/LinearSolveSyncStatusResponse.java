package com.hiarc.hiarc.domain.announcement.dto.response;

import com.hiarc.hiarc.domain.announcement.domain.Announcement;
import com.hiarc.hiarc.domain.announcement.domain.LinearSolveSyncState;
import java.time.OffsetDateTime;

/**
 * 관리자 화면에 보여 줄 LinearSolve 공지 동기화 상태.
 *
 * <p>이 값이 필요한 이유는 <b>LinearSolve 에 공지 조회 API 가 없어서</b>다. 실제로 무엇이 올라가 있는지 대조할 방법이 없으니,
 * 우리 기록을 그대로 드러내는 것이 운영자가 가진 유일한 창이다.
 *
 * @param isSynced LinearSolve 에 올라가 있는가. {@code false} 인데 {@code syncFailedAt} 이 있으면 미해결 실패다
 * @param syncError 실패 사유. 성공했지만 특기 사항이 있는 경우({@code author_fallback})에도 채워지므로
 *     {@code syncFailedAt} 과 함께 읽어야 한다 — 실패 여부의 기준은 {@code syncFailedAt} 이다
 */
public record LinearSolveSyncStatusResponse(
        Boolean isSynced, String noticeId, OffsetDateTime syncedAt, OffsetDateTime syncFailedAt, String syncError) {

    public static LinearSolveSyncStatusResponse from(Announcement announcement) {
        LinearSolveSyncState state = announcement.getLinearSolveSyncState();
        return new LinearSolveSyncStatusResponse(
                state.isSynced(),
                state.getNoticeId(),
                state.getSyncedAt(),
                state.getSyncFailedAt(),
                state.getSyncError());
    }
}
