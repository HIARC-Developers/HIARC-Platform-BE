package com.hiarc.hiarc.domain.announcement.application;

import com.hiarc.hiarc.domain.announcement.application.support.NoticePayloadFactory;
import com.hiarc.hiarc.domain.announcement.dao.AnnouncementRepository;
import com.hiarc.hiarc.domain.announcement.domain.Announcement;
import com.hiarc.hiarc.domain.common.dao.AttachmentRepository;
import com.hiarc.hiarc.domain.common.dao.ImageRepository;
import com.hiarc.hiarc.domain.study.domain.Study;
import com.hiarc.hiarc.global.linearsolve.LinearSolvePartnerService;
import com.hiarc.hiarc.global.linearsolve.dto.UpsertNoticeRequest;
import com.hiarc.hiarc.global.linearsolve.dto.UpsertNoticeResponse;
import com.hiarc.hiarc.global.linearsolve.support.LinearSolveRetryPolicy;
import com.hiarc.hiarc.global.properties.WebProperties;
import java.time.OffsetDateTime;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

/**
 * 하이아크 공지를 LinearSolve 로 단방향 push 한다.
 *
 * <p><b>원본은 하이아크다.</b> LinearSolve 에서 읽어오지 않는다 — 조회 API 자체가 없다. 따라서 "무엇이 올라가 있는가" 는
 * {@code Announcement} 의 동기화 상태가 유일한 근거이며, 그 기록이 곧 회수(delete) 수단이다.
 *
 * <p><b>재시도 판정은 여기서 한다.</b> 리스너가 아니라 서비스에서 삼키는 이유는 Spring 의 롤백 표시 때문이다 —
 * {@code @Transactional} 인 이 메서드가 예외를 던지면 참여 중인 트랜잭션이 rollback-only 로 표시되고, 리스너가 그
 * 예외를 잡아 정상 반환하면 커밋 시점에 {@code UnexpectedRollbackException} 이 터진다. 결국 재시도를 막지도 못한다.
 *
 * <p><b>대상 판정이 곧 회수 조건이다.</b> 공개 → 비공개 전환, 스터디 공지 → 일반 공지 전환처럼 대상에서 벗어나는 변화는
 * 모두 같은 경로로 들어와 {@code DELETE} 로 이어진다. 판정을 한 곳({@link #isSyncTarget})에 모아 두는 이유다.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class AnnouncementSyncService {

    private final AnnouncementRepository announcementRepository;
    private final ImageRepository imageRepository;
    private final AttachmentRepository attachmentRepository;
    private final LinearSolvePartnerService linearSolvePartnerService;
    private final AnnouncementSyncStateWriter syncStateWriter;
    private final WebProperties webProperties;

    /**
     * 공지 1건을 현재 상태에 맞춰 동기화한다 — 대상이면 upsert, 아니면 (올라가 있었다면) 회수.
     *
     * <p>실패하면 별도 트랜잭션에 사유를 남긴 뒤, {@link LinearSolveRetryPolicy} 가 재시도할 값어치가 있다고 보면
     * <b>예외를 다시 던진다</b>. 던져야 {@code event_publication} 에 미완료로 남아 {@code EventRetryManager} 가
     * 재시도한다. upsert 가 멱등이라 재시도는 안전하다. 재시도해도 결과가 같은 오류는 기록만 남기고 삼킨다.
     */
    @Transactional
    public void sync(Long announcementId) {
        Announcement announcement =
                announcementRepository.findById(announcementId).orElse(null);
        if (announcement == null) {
            log.warn("[AnnouncementSync] 공지 {}를 찾을 수 없어 동기화를 건너뜁니다.", announcementId);
            return;
        }

        try {
            if (isSyncTarget(announcement)) {
                pushNotice(announcement);
            } else {
                withdrawIfPushed(announcement);
            }
        } catch (RuntimeException e) {
            // 실패 기록은 어느 쪽이든 남는다 — 별도 트랜잭션이라 이 트랜잭션이 롤백돼도 살아남는다.
            syncStateWriter.markFailed(announcementId, OffsetDateTime.now(), describe(e));

            if (LinearSolveRetryPolicy.isRetryable(e)) {
                throw e;
            }
            log.error("[AnnouncementSync] 재시도해도 해소되지 않는 오류라 재시도 대상에서 제외합니다. announcementId={}", announcementId, e);
        }
    }

    /**
     * 이미 삭제된 공지를 LinearSolve 에서 내린다.
     *
     * <p>리스너가 도는 시점에는 엔티티가 없어 다시 읽을 수 없으므로 필요한 식별자를 이벤트가 실어 온다. 여기서는 기록할
     * 대상도 없어 실패 상태를 남기지 못한다 — 예외만 던져 재시도에 맡긴다.
     */
    @Transactional
    public void revoke(Long announcementId, String linearSolveStudyId, String noticeId) {
        if (!StringUtils.hasText(linearSolveStudyId) || !StringUtils.hasText(noticeId)) {
            // 올라간 적이 없는 공지다 — 내릴 것이 없다.
            return;
        }
        try {
            linearSolvePartnerService.deleteNotice(linearSolveStudyId, String.valueOf(announcementId));
        } catch (RuntimeException e) {
            // 공지가 이미 없으니 기록할 곳도 없다 — 재시도할 값어치가 있을 때만 던진다.
            if (LinearSolveRetryPolicy.isRetryable(e)) {
                throw e;
            }
            log.error(
                    "[AnnouncementSync] 삭제된 공지를 내리지 못했고 재시도해도 해소되지 않습니다."
                            + " announcementId={} linearSolveStudyId={} noticeId={} — 수동 정리가 필요합니다.",
                    announcementId,
                    linearSolveStudyId,
                    noticeId,
                    e);
            return;
        }
        log.info(
                "[AnnouncementSync] 삭제된 공지를 LinearSolve 에서 내렸습니다. announcementId={} linearSolveStudyId={}",
                announcementId,
                linearSolveStudyId);
    }

    /**
     * 동기화 대상 판정 (PLAN §3.5). 넷을 <b>모두</b> 만족해야 push 한다.
     *
     * <ol>
     *   <li>스터디 공지여야 한다 — 일반 공지는 LinearSolve 에 보낼 자리가 없다
     *   <li>공개 공지여야 한다 (부록 A D27)
     *   <li>공개 스터디여야 한다 (부록 A D28)
     *   <li>그 스터디가 이미 프로비저닝돼 있어야 한다 — 없는 스터디에 공지를 걸 수 없다
     * </ol>
     */
    private boolean isSyncTarget(Announcement announcement) {
        if (!announcement.isStudyAnnouncement() || !Boolean.TRUE.equals(announcement.getIsPublic())) {
            return false;
        }
        Study study = announcement.getStudy();
        return study.isPublicStudy() && study.isProvisionedToLinearSolve();
    }

    private void pushNotice(Announcement announcement) {
        Long announcementId = announcement.getId();
        String sourceUrl = webProperties.noticeUrl(announcementId);

        UpsertNoticeRequest request = NoticePayloadFactory.from(
                announcement,
                sourceUrl,
                Math.toIntExact(imageRepository.countByAnnouncementId(announcementId)),
                Math.toIntExact(attachmentRepository.countByAnnouncementId(announcementId)));

        UpsertNoticeResponse response = linearSolvePartnerService.upsertNotice(
                announcement.getStudy().getLinearSolveStudyId(), String.valueOf(announcementId), request);

        announcement.markSyncedToLinearSolve(response.noticeId(), OffsetDateTime.now());

        // author_fallback 은 실패가 아니다 — 공지는 정상 등록됐고 작성자만 팀 주인으로 바뀌었다.
        // 실패로 기록하면 운영 화면의 실패 목록이 오염되므로 사유만 남긴다.
        if (StringUtils.hasText(response.authorFallback())) {
            announcement.noteLinearSolveSyncWarning("author_fallback: " + response.authorFallback());
        }
        announcementRepository.save(announcement);
    }

    /** 대상에서 벗어난 공지 — 올라간 적이 있으면 내린다. 공개→비공개 전환이 여기로 들어온다(D27). */
    private void withdrawIfPushed(Announcement announcement) {
        if (!announcement.isSyncedToLinearSolve()) {
            return;
        }

        String linearSolveStudyId =
                announcement.getStudy() == null ? null : announcement.getStudy().getLinearSolveStudyId();

        if (!StringUtils.hasText(linearSolveStudyId)) {
            // 스터디 참조가 끊긴 뒤에야 대상에서 벗어난 경우. 경로가 없으니 우리 손으로는 내릴 수 없다.
            // 상태를 지우지 않고 남겨 둔다 — 관리자 화면(M4-1)에 "올라가 있는데 대상이 아님" 으로 보여야
            // 운영자가 수동으로 정리할 수 있다. 재시도해도 해결되지 않으므로 예외는 던지지 않는다.
            log.error(
                    "[AnnouncementSync] 공지를 LinearSolve 에서 내릴 경로가 없습니다. announcementId={} noticeId={}"
                            + " — 스터디 참조가 끊겨 study_id 를 알 수 없습니다. 수동 정리가 필요합니다.",
                    announcement.getId(),
                    announcement.getLinearSolveNoticeId());
            return;
        }

        linearSolvePartnerService.deleteNotice(linearSolveStudyId, String.valueOf(announcement.getId()));
        announcement.clearLinearSolveSyncState();
        announcementRepository.save(announcement);
        log.info("[AnnouncementSync] 동기화 대상에서 벗어나 LinearSolve 에서 내렸습니다. announcementId={}", announcement.getId());
    }

    private static String describe(RuntimeException e) {
        return e.getClass().getSimpleName() + ": " + e.getMessage();
    }
}
