package com.hiarc.hiarc.global.modulith;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.TimeUnit;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.modulith.events.EventPublication;
import org.springframework.modulith.events.IncompleteEventPublications;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/**
 * Spring Modulith 이벤트 재시도 관리자 (gdsc 패턴).
 *
 * <p>짧은 시간(최대 10초) 내 처리되는 이벤트 핸들러 작업을 상정한다. 재시작 시 republish 대신 이 관리자가 유실 이벤트를 재제출하므로, 모든 핸들러는 멱등해야
 * 한다.
 *
 * <p>일반 재시도: 발행 후 최소 재시도 시간(10초)~최대 재시도 시간(30초) 사이의 미완료 이벤트를 재시도 간격(5초)마다 재제출한다.
 *
 * <p>DLQ 처리: 최대 재시도 시간(30초)을 초과한 미완료 이벤트는 데드 레터로 간주하고 warn 로깅한다(별도 완료 처리·DLQ 이동은 하지 않음 —
 * event_publication 테이블에서 completion_date IS NULL 행으로 추적 가능).
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class EventRetryManager {

    public static final int RETRY_INTERVAL_SECOND = 5;
    public static final int DLQ_INTERVAL_MINUTE = 60;
    public static final int MIN_RETRY_AGE_SECOND = 10;
    public static final int MAX_RETRY_AGE_SECOND = 30;

    private final IncompleteEventPublications incompletePublications;

    @Scheduled(fixedDelay = RETRY_INTERVAL_SECOND, timeUnit = TimeUnit.SECONDS)
    public void retryIncompleteEvents() {
        Instant now = Instant.now();
        Instant retryRangeStart = now.minusSeconds(MAX_RETRY_AGE_SECOND);
        Instant retryRangeEnd = now.minusSeconds(MIN_RETRY_AGE_SECOND);

        incompletePublications.resubmitIncompletePublications(
                publication -> isWithinRetryRange(publication, retryRangeStart, retryRangeEnd));
    }

    private static boolean isWithinRetryRange(
            EventPublication publication, Instant retryRangeStart, Instant retryRangeEnd) {
        Instant publicationDate = publication.getPublicationDate();
        boolean shouldRetry = publicationDate.isAfter(retryRangeStart) && publicationDate.isBefore(retryRangeEnd);

        if (shouldRetry) {
            log.info("[EventRetryManager] 이벤트 재시도: uuid={}", publication.getIdentifier());
        }

        return shouldRetry;
    }

    @Scheduled(fixedDelay = DLQ_INTERVAL_MINUTE, timeUnit = TimeUnit.MINUTES)
    public void logDeadLetterEvents() {
        List<UUID> deadLetterIds = getDeadLetterIds();

        if (!deadLetterIds.isEmpty()) {
            log.warn("[EventRetryManager] 데드 레터 발생: ids={}", deadLetterIds);
        }
    }

    private List<UUID> getDeadLetterIds() {
        Instant retryRangeStart = Instant.now().minusSeconds(MAX_RETRY_AGE_SECOND);
        List<UUID> deadLetterIds = new ArrayList<>();

        incompletePublications.resubmitIncompletePublications(
                publication -> captureDeadLetterAndAlwaysReturnFalse(publication, deadLetterIds, retryRangeStart));

        return deadLetterIds;
    }

    /** 재시도 창 시작 이전의 이벤트를 데드 레터로 판정해 ID를 캡처한다. 항상 false를 반환해 재제출은 하지 않는다. */
    private static boolean captureDeadLetterAndAlwaysReturnFalse(
            EventPublication publication, List<UUID> deadLetterIds, Instant retryRangeStart) {
        if (isDeadLetter(publication, retryRangeStart)) {
            deadLetterIds.add(publication.getIdentifier());
        }
        return false;
    }

    private static boolean isDeadLetter(EventPublication publication, Instant retryRangeStart) {
        return publication.getPublicationDate().isBefore(retryRangeStart);
    }
}
