package com.hiarc.hiarc.domain.announcement.domain;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

/** {@link LinearSolveSyncState} 단위 테스트. */
class LinearSolveSyncStateTest {

    private static final OffsetDateTime T1 = OffsetDateTime.of(2026, 4, 1, 12, 0, 0, 0, ZoneOffset.UTC);
    private static final OffsetDateTime T2 = OffsetDateTime.of(2026, 4, 2, 12, 0, 0, 0, ZoneOffset.UTC);

    private LinearSolveSyncState state() {
        return new LinearSolveSyncState();
    }

    @Test
    @DisplayName("초기 상태는 동기화된 적이 없다")
    void freshStateIsNotSynced() {
        LinearSolveSyncState state = state();

        assertThat(state.getNoticeId()).isNull();
        assertThat(state.getSyncedAt()).isNull();
        assertThat(state.getSyncFailedAt()).isNull();
        assertThat(state.getSyncError()).isNull();
        assertThat(state.isSynced()).isFalse();
    }

    @Nested
    @DisplayName("markSynced()")
    class MarkSynced {

        @Test
        @DisplayName("공지 id 와 시각을 기록하고 동기화된 상태가 된다")
        void recordsNoticeIdAndTimestamp() {
            LinearSolveSyncState state = state();

            state.markSynced("notice-1", T1);

            assertThat(state.getNoticeId()).isEqualTo("notice-1");
            assertThat(state.getSyncedAt()).isEqualTo(T1);
            assertThat(state.isSynced()).isTrue();
        }

        @Test
        @DisplayName("직전 실패 기록을 지운다 — 성공했으므로 조치할 것이 없다")
        void clearsPreviousFailure() {
            LinearSolveSyncState state = state();
            state.markFailed(T1, "LINEARSOLVE_RATE_LIMITED");

            state.markSynced("notice-1", T2);

            assertThat(state.getSyncFailedAt()).isNull();
            assertThat(state.getSyncError()).isNull();
        }
    }

    @Nested
    @DisplayName("markFailed()")
    class MarkFailed {

        @Test
        @DisplayName("실패 시각과 사유를 기록한다")
        void recordsFailure() {
            LinearSolveSyncState state = state();

            state.markFailed(T1, "LINEARSOLVE_API_ERROR");

            assertThat(state.getSyncFailedAt()).isEqualTo(T1);
            assertThat(state.getSyncError()).isEqualTo("LINEARSOLVE_API_ERROR");
        }

        @Test
        @DisplayName("이전 성공 기록(noticeId·syncedAt)은 건드리지 않는다 — 회수하려면 그 id 가 필요하다")
        void keepsPreviousSuccess() {
            LinearSolveSyncState state = state();
            state.markSynced("notice-1", T1);

            state.markFailed(T2, "LINEARSOLVE_API_ERROR");

            assertThat(state.getNoticeId()).isEqualTo("notice-1");
            assertThat(state.getSyncedAt()).isEqualTo(T1);
            assertThat(state.isSynced()).isTrue();
        }

        @Test
        @DisplayName("사유가 컬럼 폭(500)을 넘으면 잘라 낸다")
        void truncatesLongReason() {
            LinearSolveSyncState state = state();
            String tooLong = "x".repeat(LinearSolveSyncState.MAX_ERROR_LENGTH + 100);

            state.markFailed(T1, tooLong);

            assertThat(state.getSyncError()).hasSize(LinearSolveSyncState.MAX_ERROR_LENGTH);
        }

        @Test
        @DisplayName("경계값(정확히 500자)은 그대로 보존한다")
        void keepsExactBoundaryLength() {
            LinearSolveSyncState state = state();
            String exact = "x".repeat(LinearSolveSyncState.MAX_ERROR_LENGTH);

            state.markFailed(T1, exact);

            assertThat(state.getSyncError()).isEqualTo(exact);
        }

        @Test
        @DisplayName("사유가 null 이어도 NPE 없이 기록된다")
        void nullReasonIsSafe() {
            LinearSolveSyncState state = state();

            state.markFailed(T1, null);

            assertThat(state.getSyncFailedAt()).isEqualTo(T1);
            assertThat(state.getSyncError()).isNull();
        }
    }

    @Nested
    @DisplayName("noteWarning()")
    class NoteWarning {

        @Test
        @DisplayName("사유만 남기고 실패 시각은 채우지 않는다 — 실패 목록에 섞이면 안 된다")
        void recordsReasonWithoutFailing() {
            LinearSolveSyncState state = state();
            state.markSynced("notice-1", T1);

            state.noteWarning("author_fallback: 팀 밖 계정이라 팀 주인으로 대체됨");

            assertThat(state.getSyncError()).isEqualTo("author_fallback: 팀 밖 계정이라 팀 주인으로 대체됨");
            assertThat(state.getSyncFailedAt()).isNull();
            assertThat(state.isSynced()).isTrue();
        }

        @Test
        @DisplayName("긴 사유는 잘라 낸다")
        void truncatesLongReason() {
            LinearSolveSyncState state = state();

            state.noteWarning("x".repeat(LinearSolveSyncState.MAX_ERROR_LENGTH + 1));

            assertThat(state.getSyncError()).hasSize(LinearSolveSyncState.MAX_ERROR_LENGTH);
        }
    }

    @Nested
    @DisplayName("clear()")
    class Clear {

        @Test
        @DisplayName("회수 후에는 성공·실패 기록을 모두 지운다")
        void clearsEverything() {
            LinearSolveSyncState state = state();
            state.markSynced("notice-1", T1);
            state.markFailed(T2, "사유");

            state.clear();

            assertThat(state.getNoticeId()).isNull();
            assertThat(state.getSyncedAt()).isNull();
            assertThat(state.getSyncFailedAt()).isNull();
            assertThat(state.getSyncError()).isNull();
            assertThat(state.isSynced()).isFalse();
        }
    }

    @Nested
    @DisplayName("isSynced()")
    class IsSynced {

        @Test
        @DisplayName("공백 id 는 동기화된 것으로 보지 않는다")
        void blankNoticeIdIsNotSynced() {
            LinearSolveSyncState state = state();

            state.markSynced("   ", T1);

            assertThat(state.isSynced()).isFalse();
        }
    }
}
