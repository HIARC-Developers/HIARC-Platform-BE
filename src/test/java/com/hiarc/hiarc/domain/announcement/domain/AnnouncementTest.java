package com.hiarc.hiarc.domain.announcement.domain;

import static org.assertj.core.api.Assertions.assertThat;

import com.hiarc.hiarc.domain.study.domain.Study;
import com.hiarc.hiarc.support.fixture.MemberFixture;
import com.hiarc.hiarc.support.fixture.StudyFixture;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

/**
 * {@link Announcement} 의 LinearSolve 동기화 상태 위임 테스트.
 *
 * <p>@Embedded 는 네 컬럼이 모두 {@code null} 인 행을 {@code null} 필드로 읽어 오므로, 엔티티가 그 null 을 감추고
 * 항상 쓸 수 있는 상태를 돌려주는지가 핵심이다.
 */
class AnnouncementTest {

    private static final OffsetDateTime T1 = OffsetDateTime.of(2026, 4, 1, 12, 0, 0, 0, ZoneOffset.UTC);
    private static final OffsetDateTime T2 = OffsetDateTime.of(2026, 4, 2, 12, 0, 0, 0, ZoneOffset.UTC);

    private Announcement studyAnnouncement() {
        Study study = StudyFixture.publicWithId(1L, MemberFixture.instructor(2L));
        return Announcement.createStudyAnnouncement("공지", null, null, null, "본문", true, study.getSemester(), study);
    }

    @Nested
    @DisplayName("동기화 상태 접근")
    class SyncStateAccess {

        @Test
        @DisplayName("새 공지는 동기화 이력이 없지만 상태 조회는 null 을 돌려주지 않는다")
        void freshAnnouncementHasEmptyState() {
            Announcement announcement = studyAnnouncement();

            assertThat(announcement.getLinearSolveSyncState()).isNotNull();
            assertThat(announcement.isSyncedToLinearSolve()).isFalse();
            assertThat(announcement.getLinearSolveNoticeId()).isNull();
        }

        @Test
        @DisplayName("markSyncedToLinearSolve 로 공지 id 와 시각이 기록된다")
        void marksSynced() {
            Announcement announcement = studyAnnouncement();

            announcement.markSyncedToLinearSolve("notice-1", T1);

            assertThat(announcement.isSyncedToLinearSolve()).isTrue();
            assertThat(announcement.getLinearSolveNoticeId()).isEqualTo("notice-1");
            assertThat(announcement.getLinearSolveSyncState().getSyncedAt()).isEqualTo(T1);
        }

        @Test
        @DisplayName("동기화된 적 없는 공지에 실패를 기록해도 NPE 가 나지 않는다")
        void marksFailedOnFreshAnnouncement() {
            Announcement announcement = studyAnnouncement();

            announcement.markLinearSolveSyncFailed(T1, "LINEARSOLVE_API_ERROR");

            assertThat(announcement.getLinearSolveSyncState().getSyncFailedAt()).isEqualTo(T1);
            assertThat(announcement.getLinearSolveSyncState().getSyncError()).isEqualTo("LINEARSOLVE_API_ERROR");
            // 실패는 "올라가 있음" 이 아니다 — 회수 대상이 되면 안 된다
            assertThat(announcement.isSyncedToLinearSolve()).isFalse();
        }

        @Test
        @DisplayName("실패 후 성공하면 실패 기록이 지워진다")
        void successClearsFailure() {
            Announcement announcement = studyAnnouncement();
            announcement.markLinearSolveSyncFailed(T1, "LINEARSOLVE_RATE_LIMITED");

            announcement.markSyncedToLinearSolve("notice-1", T2);

            assertThat(announcement.getLinearSolveSyncState().getSyncFailedAt()).isNull();
            assertThat(announcement.getLinearSolveSyncState().getSyncError()).isNull();
        }

        @Test
        @DisplayName("noteLinearSolveSyncWarning 은 성공 상태를 유지한 채 사유만 남긴다")
        void warningKeepsSyncedState() {
            Announcement announcement = studyAnnouncement();
            announcement.markSyncedToLinearSolve("notice-1", T1);

            announcement.noteLinearSolveSyncWarning("author_fallback");

            assertThat(announcement.isSyncedToLinearSolve()).isTrue();
            assertThat(announcement.getLinearSolveSyncState().getSyncError()).isEqualTo("author_fallback");
            assertThat(announcement.getLinearSolveSyncState().getSyncFailedAt()).isNull();
        }

        @Test
        @DisplayName("clearLinearSolveSyncState 후에는 회수 대상이 아니다")
        void clearResetsState() {
            Announcement announcement = studyAnnouncement();
            announcement.markSyncedToLinearSolve("notice-1", T1);

            announcement.clearLinearSolveSyncState();

            assertThat(announcement.isSyncedToLinearSolve()).isFalse();
            assertThat(announcement.getLinearSolveNoticeId()).isNull();
        }

        @Test
        @DisplayName("상태를 읽기만 해서는 엔티티에 상태가 붙지 않는다 — 빈 상태 조회가 dirty 를 만들지 않는다")
        void readingDoesNotAttachState() {
            Announcement announcement = studyAnnouncement();

            announcement.getLinearSolveSyncState();

            assertThat(announcement.isSyncedToLinearSolve()).isFalse();
        }
    }
}
