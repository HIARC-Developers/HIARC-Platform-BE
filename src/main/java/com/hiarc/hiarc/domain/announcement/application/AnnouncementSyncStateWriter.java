package com.hiarc.hiarc.domain.announcement.application;

import com.hiarc.hiarc.domain.announcement.dao.AnnouncementRepository;
import com.hiarc.hiarc.domain.announcement.domain.Announcement;
import java.time.OffsetDateTime;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

/**
 * 동기화 <b>실패</b> 기록만 별도 트랜잭션으로 남기는 좁은 협력자.
 *
 * <p>실패 경로는 "기록을 남긴 뒤 예외를 다시 던진다" 인데, 같은 트랜잭션에서 기록하면 그 예외가 곧바로 롤백을 부른다 —
 * 기록이 통째로 사라져 운영자는 아무것도 보지 못하고 재시도만 반복된다. 그래서 {@code REQUIRES_NEW} 로 분리한다.
 *
 * <p>자기 호출(self-invocation)로는 프록시를 타지 않아 전파 속성이 무시되므로, 같은 클래스의 private 메서드가 아니라
 * <b>별도 빈</b>이어야 한다.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class AnnouncementSyncStateWriter {

    private final AnnouncementRepository announcementRepository;

    /**
     * 실패 사실을 독립 트랜잭션에서 커밋한다.
     *
     * <p>여기서 나는 예외는 삼킨다 — 기록에 실패했다고 원래 오류를 가리면 안 된다. 호출부는 이 메서드가 끝난 뒤 원래 예외를
     * 그대로 다시 던진다.
     */
    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void markFailed(Long announcementId, OffsetDateTime failedAt, String reason) {
        try {
            Announcement announcement =
                    announcementRepository.findById(announcementId).orElse(null);
            if (announcement == null) {
                return;
            }
            announcement.markLinearSolveSyncFailed(failedAt, reason);
            announcementRepository.save(announcement);
        } catch (RuntimeException e) {
            log.warn("[AnnouncementSync] 동기화 실패 기록에 실패했습니다. announcementId={}", announcementId, e);
        }
    }
}
