package com.hiarc.hiarc.domain.announcement.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Embeddable;
import java.time.OffsetDateTime;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

/**
 * 공지 1건의 LinearSolve 동기화 상태.
 *
 * <p><b>왜 별도 테이블이 아닌가</b>(부록 A D32): 공지 upsert 가 {@code external_id} 기준 멱등이라 공지 1건당 LinearSolve
 * 공지 1건이고, 무엇보다 <b>LinearSolve 에 공지 조회 API 가 없다</b> — 실제 상태와 대조(reconcile)할 방법이 없어 이 기록이
 * 유일한 근거다. 유일한 근거를 조인 하나 건너에 둘 이유가 없다.
 *
 * <p>성공과 실패를 각각 다른 필드에 남긴다. 실패를 성공으로 덮어쓰지 않고, 성공했다고 과거 실패를 지우지도 않는다 —
 * "언제 성공했고 마지막 실패는 언제 무엇이었나" 가 운영자에게 필요한 정보다. 다만 {@link #clear()} 로 회수(delete)한
 * 뒤에는 둘 다 지운다. 그 공지는 더 이상 LinearSolve 에 없기 때문이다.
 */
@Getter
@Embeddable
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class LinearSolveSyncState {

    /** {@code syncError} 컬럼 폭. 초과분은 저장 전에 잘라낸다 — 오류 문구 때문에 저장이 실패하면 본말전도다. */
    static final int MAX_ERROR_LENGTH = 500;

    /** LinearSolve 가 부여한 공지 id. {@code null} 이면 한 번도 동기화된 적이 없거나 회수됐다. */
    @Column(name = "linear_solve_notice_id")
    private String noticeId;

    @Column(name = "linear_solve_synced_at")
    private OffsetDateTime syncedAt;

    @Column(name = "linear_solve_sync_failed_at")
    private OffsetDateTime syncFailedAt;

    @Column(name = "linear_solve_sync_error", length = MAX_ERROR_LENGTH)
    private String syncError;

    /** upsert 성공. 직전 실패 기록은 지운다 — 성공했으므로 더 이상 조치할 것이 없다. */
    public void markSynced(String noticeId, OffsetDateTime syncedAt) {
        this.noticeId = noticeId;
        this.syncedAt = syncedAt;
        this.syncFailedAt = null;
        this.syncError = null;
    }

    /**
     * 동기화 실패. {@code noticeId}·{@code syncedAt} 은 건드리지 않는다 — 이전에 성공했다면 LinearSolve 에는 그 시점 내용이
     * 아직 남아 있고, 회수하려면 그 id 가 필요하다.
     */
    public void markFailed(OffsetDateTime failedAt, String reason) {
        this.syncFailedAt = failedAt;
        this.syncError = truncate(reason);
    }

    /**
     * 성공했지만 특기할 것이 있을 때({@code author_fallback} 등) 사유만 남긴다. 실패가 아니므로
     * {@code syncFailedAt} 은 채우지 않는다 — 운영 화면에서 실패 목록에 섞이면 안 된다.
     */
    public void noteWarning(String reason) {
        this.syncError = truncate(reason);
    }

    /** 회수(delete) 완료. 이 공지는 더 이상 LinearSolve 에 없다. */
    public void clear() {
        this.noticeId = null;
        this.syncedAt = null;
        this.syncFailedAt = null;
        this.syncError = null;
    }

    /** 한 번이라도 동기화에 성공해 LinearSolve 에 공지가 존재하는가 — 회수 대상 판정에 쓴다. */
    public boolean isSynced() {
        return noticeId != null && !noticeId.isBlank();
    }

    private static String truncate(String reason) {
        if (reason == null) {
            return null;
        }
        return reason.length() <= MAX_ERROR_LENGTH ? reason : reason.substring(0, MAX_ERROR_LENGTH);
    }
}
