package com.hiarc.hiarc.domain.announcement.application;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import com.hiarc.hiarc.domain.announcement.dao.AnnouncementRepository;
import com.hiarc.hiarc.domain.announcement.domain.Announcement;
import com.hiarc.hiarc.domain.announcement.domain.AnnouncementType;
import com.hiarc.hiarc.domain.common.dao.AttachmentRepository;
import com.hiarc.hiarc.domain.common.dao.ImageRepository;
import com.hiarc.hiarc.domain.member.domain.Member;
import com.hiarc.hiarc.domain.study.domain.Study;
import com.hiarc.hiarc.global.common.apiPayload.code.status.ErrorStatus;
import com.hiarc.hiarc.global.common.exception.GeneralException;
import com.hiarc.hiarc.global.linearsolve.LinearSolvePartnerService;
import com.hiarc.hiarc.global.linearsolve.dto.UpsertNoticeRequest;
import com.hiarc.hiarc.global.linearsolve.dto.UpsertNoticeResponse;
import com.hiarc.hiarc.global.properties.WebProperties;
import com.hiarc.hiarc.support.fixture.MemberFixture;
import com.hiarc.hiarc.support.fixture.StudyFixture;
import java.time.OffsetDateTime;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.util.ReflectionTestUtils;

/** {@link AnnouncementSyncService} 단위 테스트. LinearSolve 는 실제로 호출하지 않는다. */
@ExtendWith(MockitoExtension.class)
class AnnouncementSyncServiceTest {

    private static final Long ANNOUNCEMENT_ID = 42L;
    private static final Long STUDY_ID = 10L;
    private static final String LS_STUDY_ID = "ls-study-1";
    private static final String LS_NOTICE_ID = "ls-notice-1";
    private static final String BASE_URL = "https://hiarc.test";

    @Mock
    private AnnouncementRepository announcementRepository;

    @Mock
    private ImageRepository imageRepository;

    @Mock
    private AttachmentRepository attachmentRepository;

    @Mock
    private LinearSolvePartnerService linearSolvePartnerService;

    @Mock
    private AnnouncementSyncStateWriter syncStateWriter;

    private AnnouncementSyncService announcementSyncService;

    private Member author;

    @BeforeEach
    void setUp() {
        author = MemberFixture.instructor(1L);
        ReflectionTestUtils.setField(author, "linearSolveHandle", "author_handle");
        announcementSyncService = new AnnouncementSyncService(
                announcementRepository,
                imageRepository,
                attachmentRepository,
                linearSolvePartnerService,
                syncStateWriter,
                new WebProperties(BASE_URL));
    }

    private Announcement announcement(Study study, boolean isPublic) {
        Announcement created = Announcement.createStudyAnnouncement(
                "공지", null, null, null, "본문", isPublic, study == null ? null : study.getSemester(), study);
        ReflectionTestUtils.setField(created, "id", ANNOUNCEMENT_ID);
        ReflectionTestUtils.setField(created, "createdBy", author);
        return created;
    }

    private void stubFound(Announcement announcement) {
        when(announcementRepository.findById(ANNOUNCEMENT_ID)).thenReturn(Optional.of(announcement));
    }

    private void stubCounts() {
        lenient().when(imageRepository.countByAnnouncementId(ANNOUNCEMENT_ID)).thenReturn(0L);
        lenient()
                .when(attachmentRepository.countByAnnouncementId(ANNOUNCEMENT_ID))
                .thenReturn(0L);
    }

    private static UpsertNoticeResponse upsertResponse(String authorFallback) {
        return new UpsertNoticeResponse(LS_NOTICE_ID, true, OffsetDateTime.now(), authorFallback);
    }

    @Nested
    @DisplayName("동기화 대상 — upsert")
    class SyncTarget {

        @Test
        @DisplayName("공개 스터디의 공개 공지는 upsert 하고 notice_id 를 기록한다")
        void pushesPublicStudyAnnouncement() {
            Study study = StudyFixture.provisioned(STUDY_ID, author, LS_STUDY_ID);
            Announcement target = announcement(study, true);
            stubFound(target);
            stubCounts();
            when(linearSolvePartnerService.upsertNotice(any(), any(), any())).thenReturn(upsertResponse(null));

            announcementSyncService.sync(ANNOUNCEMENT_ID);

            verify(linearSolvePartnerService).upsertNotice(eq(LS_STUDY_ID), eq("42"), any());
            assertThat(target.isSyncedToLinearSolve()).isTrue();
            assertThat(target.getLinearSolveNoticeId()).isEqualTo(LS_NOTICE_ID);
            assertThat(target.getLinearSolveSyncState().getSyncedAt()).isNotNull();
            verify(announcementRepository).save(target);
        }

        @Test
        @DisplayName("우리 공지 id 를 external_id 로, LinearSolve 스터디 id 를 경로로 쓴다")
        void usesCorrectIdentifiers() {
            Study study = StudyFixture.provisioned(STUDY_ID, author, LS_STUDY_ID);
            stubFound(announcement(study, true));
            stubCounts();
            when(linearSolvePartnerService.upsertNotice(any(), any(), any())).thenReturn(upsertResponse(null));

            announcementSyncService.sync(ANNOUNCEMENT_ID);

            verify(linearSolvePartnerService).upsertNotice(eq(LS_STUDY_ID), eq(String.valueOf(ANNOUNCEMENT_ID)), any());
        }

        @Test
        @DisplayName("source_url 은 hiarc.web.base-url 기준으로 만들어진다")
        void buildsSourceUrl() {
            Study study = StudyFixture.provisioned(STUDY_ID, author, LS_STUDY_ID);
            stubFound(announcement(study, true));
            stubCounts();
            when(linearSolvePartnerService.upsertNotice(any(), any(), any())).thenReturn(upsertResponse(null));

            announcementSyncService.sync(ANNOUNCEMENT_ID);

            ArgumentCaptor<UpsertNoticeRequest> captor = ArgumentCaptor.forClass(UpsertNoticeRequest.class);
            verify(linearSolvePartnerService).upsertNotice(any(), any(), captor.capture());
            assertThat(captor.getValue().sourceUrl()).isEqualTo(BASE_URL + "/notices/42");
        }

        @Test
        @DisplayName("이미지·첨부 개수가 본문 안내 문구에 반영된다")
        void countsFlowIntoBody() {
            Study study = StudyFixture.provisioned(STUDY_ID, author, LS_STUDY_ID);
            stubFound(announcement(study, true));
            when(imageRepository.countByAnnouncementId(ANNOUNCEMENT_ID)).thenReturn(2L);
            when(attachmentRepository.countByAnnouncementId(ANNOUNCEMENT_ID)).thenReturn(1L);
            when(linearSolvePartnerService.upsertNotice(any(), any(), any())).thenReturn(upsertResponse(null));

            announcementSyncService.sync(ANNOUNCEMENT_ID);

            ArgumentCaptor<UpsertNoticeRequest> captor = ArgumentCaptor.forClass(UpsertNoticeRequest.class);
            verify(linearSolvePartnerService).upsertNotice(any(), any(), captor.capture());
            assertThat(captor.getValue().bodyMd()).contains("이미지 2장 · 첨부 1개");
        }

        @Test
        @DisplayName("author_fallback 은 성공으로 치고 사유만 기록한다")
        void authorFallbackIsSuccessWithNote() {
            Study study = StudyFixture.provisioned(STUDY_ID, author, LS_STUDY_ID);
            Announcement target = announcement(study, true);
            stubFound(target);
            stubCounts();
            when(linearSolvePartnerService.upsertNotice(any(), any(), any()))
                    .thenReturn(upsertResponse("팀 밖 계정이라 팀 주인으로 대체"));

            announcementSyncService.sync(ANNOUNCEMENT_ID);

            assertThat(target.isSyncedToLinearSolve()).isTrue();
            assertThat(target.getLinearSolveSyncState().getSyncError()).contains("author_fallback");
            // 실패가 아니므로 실패 시각은 비어 있어야 한다 — 운영 화면 실패 목록에 섞이면 안 된다
            assertThat(target.getLinearSolveSyncState().getSyncFailedAt()).isNull();
            verifyNoInteractions(syncStateWriter);
        }
    }

    @Nested
    @DisplayName("동기화 대상 아님 — 호출 없음")
    class NotSyncTarget {

        @Test
        @DisplayName("비공개 공지는 호출하지 않는다 (D27)")
        void privateAnnouncementIsSkipped() {
            Study study = StudyFixture.provisioned(STUDY_ID, author, LS_STUDY_ID);
            stubFound(announcement(study, false));

            announcementSyncService.sync(ANNOUNCEMENT_ID);

            verifyNoInteractions(linearSolvePartnerService);
        }

        @Test
        @DisplayName("비공개 스터디의 공지는 호출하지 않는다 (D28)")
        void privateStudyAnnouncementIsSkipped() {
            Study study = StudyFixture.withInstructorAndSemester(author, null);
            ReflectionTestUtils.setField(study, "id", STUDY_ID);
            study.markProvisioned(LS_STUDY_ID);
            stubFound(announcement(study, true));

            announcementSyncService.sync(ANNOUNCEMENT_ID);

            verifyNoInteractions(linearSolvePartnerService);
        }

        @Test
        @DisplayName("프로비저닝 전 스터디의 공지는 호출하지 않는다 — 걸 자리가 없다")
        void unprovisionedStudyIsSkipped() {
            Study study = StudyFixture.publicWithId(STUDY_ID, author);
            stubFound(announcement(study, true));

            announcementSyncService.sync(ANNOUNCEMENT_ID);

            verifyNoInteractions(linearSolvePartnerService);
        }

        @Test
        @DisplayName("스터디 공지가 아니면 호출하지 않는다")
        void nonStudyAnnouncementIsSkipped() {
            Announcement general = Announcement.createCommonAnnouncement(
                    "일반 공지", null, null, null, "본문", AnnouncementType.GENERAL, null, null, null, true, null);
            ReflectionTestUtils.setField(general, "id", ANNOUNCEMENT_ID);
            stubFound(general);

            announcementSyncService.sync(ANNOUNCEMENT_ID);

            verifyNoInteractions(linearSolvePartnerService);
        }

        @Test
        @DisplayName("공지가 없으면 조용히 반환한다")
        void missingAnnouncementIsSkipped() {
            when(announcementRepository.findById(anyLong())).thenReturn(Optional.empty());

            announcementSyncService.sync(ANNOUNCEMENT_ID);

            verifyNoInteractions(linearSolvePartnerService);
        }
    }

    @Nested
    @DisplayName("회수 — delete")
    class Withdraw {

        @Test
        @DisplayName("공개→비공개 전환이면 deleteNotice 를 호출하고 상태를 지운다")
        void unpublishTriggersDelete() {
            Study study = StudyFixture.provisioned(STUDY_ID, author, LS_STUDY_ID);
            Announcement target = announcement(study, false);
            target.markSyncedToLinearSolve(LS_NOTICE_ID, OffsetDateTime.now());
            stubFound(target);

            announcementSyncService.sync(ANNOUNCEMENT_ID);

            verify(linearSolvePartnerService).deleteNotice(LS_STUDY_ID, "42");
            assertThat(target.isSyncedToLinearSolve()).isFalse();
            assertThat(target.getLinearSolveNoticeId()).isNull();
            verify(announcementRepository).save(target);
        }

        @Test
        @DisplayName("올라간 적 없는 공지가 대상에서 벗어나도 아무것도 하지 않는다")
        void neverSyncedNeedsNoDelete() {
            Study study = StudyFixture.provisioned(STUDY_ID, author, LS_STUDY_ID);
            stubFound(announcement(study, false));

            announcementSyncService.sync(ANNOUNCEMENT_ID);

            verify(linearSolvePartnerService, never()).deleteNotice(any(), any());
        }

        @Test
        @DisplayName("스터디 참조가 끊겨 내릴 경로가 없으면 상태를 남긴 채 예외 없이 끝낸다")
        void danglingAnnouncementKeepsStateForOperator() {
            Announcement orphan = announcement(null, true);
            orphan.markSyncedToLinearSolve(LS_NOTICE_ID, OffsetDateTime.now());
            stubFound(orphan);

            announcementSyncService.sync(ANNOUNCEMENT_ID);

            verify(linearSolvePartnerService, never()).deleteNotice(any(), any());
            // 재시도해도 해결되지 않으므로 실패로 기록하지 않는다. 상태는 남겨 관리자 화면에 보이게 한다.
            assertThat(orphan.isSyncedToLinearSolve()).isTrue();
            verifyNoInteractions(syncStateWriter);
        }
    }

    @Nested
    @DisplayName("실패 처리")
    class Failure {

        @Test
        @DisplayName("upsert 실패 시 별도 트랜잭션에 사유를 남기고 예외를 다시 던진다")
        void recordsFailureAndRethrows() {
            Study study = StudyFixture.provisioned(STUDY_ID, author, LS_STUDY_ID);
            stubFound(announcement(study, true));
            stubCounts();
            when(linearSolvePartnerService.upsertNotice(any(), any(), any()))
                    .thenThrow(new GeneralException(ErrorStatus.LINEARSOLVE_RATE_LIMITED));

            assertThatThrownBy(() -> announcementSyncService.sync(ANNOUNCEMENT_ID))
                    .isInstanceOf(GeneralException.class)
                    .extracting(e -> ((GeneralException) e).getCode())
                    .isEqualTo(ErrorStatus.LINEARSOLVE_RATE_LIMITED);

            verify(syncStateWriter).markFailed(eq(ANNOUNCEMENT_ID), any(), any());
        }

        @Test
        @DisplayName("재시도해도 소용없는 오류(스키마 불일치)는 기록만 하고 던지지 않는다 — 무한 재제출 방지")
        void nonRetryableErrorIsRecordedButNotRethrown() {
            Study study = StudyFixture.provisioned(STUDY_ID, author, LS_STUDY_ID);
            stubFound(announcement(study, true));
            stubCounts();
            when(linearSolvePartnerService.upsertNotice(any(), any(), any()))
                    .thenThrow(new GeneralException(ErrorStatus.LINEARSOLVE_RESPONSE_SCHEMA_MISMATCH));

            announcementSyncService.sync(ANNOUNCEMENT_ID);

            verify(syncStateWriter).markFailed(eq(ANNOUNCEMENT_ID), any(), any());
        }

        @Test
        @DisplayName("delete 실패도 같은 경로로 기록되고 다시 던져진다")
        void deleteFailureIsRecorded() {
            Study study = StudyFixture.provisioned(STUDY_ID, author, LS_STUDY_ID);
            Announcement target = announcement(study, false);
            target.markSyncedToLinearSolve(LS_NOTICE_ID, OffsetDateTime.now());
            stubFound(target);
            org.mockito.Mockito.doThrow(new GeneralException(ErrorStatus.LINEARSOLVE_API_ERROR))
                    .when(linearSolvePartnerService)
                    .deleteNotice(any(), any());

            assertThatThrownBy(() -> announcementSyncService.sync(ANNOUNCEMENT_ID))
                    .isInstanceOf(GeneralException.class);

            verify(syncStateWriter).markFailed(eq(ANNOUNCEMENT_ID), any(), any());
        }
    }

    @Nested
    @DisplayName("revoke — 이미 삭제된 공지")
    class Revoke {

        @Test
        @DisplayName("식별자가 주어지면 deleteNotice 를 호출한다")
        void deletesWithGivenIdentifiers() {
            announcementSyncService.revoke(ANNOUNCEMENT_ID, LS_STUDY_ID, LS_NOTICE_ID);

            verify(linearSolvePartnerService).deleteNotice(LS_STUDY_ID, "42");
        }

        @Test
        @DisplayName("올라간 적 없는 공지(noticeId 없음)는 호출하지 않는다")
        void skipsWhenNeverSynced() {
            announcementSyncService.revoke(ANNOUNCEMENT_ID, LS_STUDY_ID, null);

            verifyNoInteractions(linearSolvePartnerService);
        }

        @Test
        @DisplayName("이미 사라진 공지(404)는 재시도하지 않는다 — 내리려던 목적은 이미 달성됐다")
        void alreadyGoneIsNotRetried() {
            org.mockito.Mockito.doThrow(new GeneralException(ErrorStatus.LINEARSOLVE_NOT_FOUND))
                    .when(linearSolvePartnerService)
                    .deleteNotice(any(), any());

            announcementSyncService.revoke(ANNOUNCEMENT_ID, LS_STUDY_ID, LS_NOTICE_ID);

            verify(linearSolvePartnerService).deleteNotice(LS_STUDY_ID, "42");
        }

        @Test
        @DisplayName("레이트 리밋이면 예외를 던져 재시도에 맡긴다")
        void rateLimitedIsRetried() {
            org.mockito.Mockito.doThrow(new GeneralException(ErrorStatus.LINEARSOLVE_RATE_LIMITED))
                    .when(linearSolvePartnerService)
                    .deleteNotice(any(), any());

            assertThatThrownBy(() -> announcementSyncService.revoke(ANNOUNCEMENT_ID, LS_STUDY_ID, LS_NOTICE_ID))
                    .isInstanceOf(GeneralException.class);
        }

        @Test
        @DisplayName("스터디 id 가 없으면 호출하지 않는다 — 경로를 만들 수 없다")
        void skipsWhenStudyIdMissing() {
            announcementSyncService.revoke(ANNOUNCEMENT_ID, null, LS_NOTICE_ID);

            verifyNoInteractions(linearSolvePartnerService);
        }
    }
}
