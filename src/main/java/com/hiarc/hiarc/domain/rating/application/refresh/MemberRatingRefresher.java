package com.hiarc.hiarc.domain.rating.application.refresh;

import com.hiarc.hiarc.domain.rating.application.refresh.RefreshResult.Outcome;
import com.hiarc.hiarc.global.properties.RatingRefreshProperties;
import com.hiarc.hiarc.global.solvedac.SolvedAcCallPurpose;
import com.hiarc.hiarc.global.solvedac.SolvedAcFacade;
import com.hiarc.hiarc.global.solvedac.SolvedAcUser;
import com.hiarc.hiarc.global.solvedac.exception.SolvedAcAuthException;
import com.hiarc.hiarc.global.solvedac.exception.SolvedAcRateLimitedException;
import com.hiarc.hiarc.global.solvedac.exception.SolvedAcUnavailableException;
import com.hiarc.hiarc.global.solvedac.exception.SolvedAcUserNotFoundException;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.ZoneId;
import java.util.Optional;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

/**
 * solved.ac 호출을 모두 끝낸 뒤에만 DB 에 쓰므로, 중간에 요청 한도에 걸리면 워커가 회원을 큐에 되돌리는 것으로 충분.
 * 스프링 프록시는 같은 객체 안의 호출에 트랜잭션을 걸지 않으므로 트랜잭션 부분은 {@link MemberRatingRecorder} 로 분리
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class MemberRatingRefresher {

    private final MemberRatingRecorder recorder;
    private final SolvedAcFacade solvedAcFacade;
    private final SolvedActivityFeedReader feedReader;
    private final RatingRefreshProperties properties;

    /** 예외를 던지지 않고 실패도 결과로 반환 */
    public RefreshResult refresh(long memberV3Id) {
        CallTally tally = new CallTally();
        try {
            Optional<RefreshTarget> loaded = recorder.loadTarget(memberV3Id);
            if (loaded.isEmpty()) {
                log.debug("rating-refresh-skipped memberId={}", memberV3Id);
                return tally.result(Outcome.SKIPPED);
            }
            return refresh(loaded.get(), tally);
        } catch (SolvedAcRateLimitedException e) {
            log.debug("rating-refresh-rate-limited memberId={} retryAfter={}", memberV3Id, e.getRetryAfter());
            return tally.result(Outcome.RATE_LIMITED);
        } catch (SolvedAcUnavailableException e) {
            // 원인은 solved.ac 클라이언트가 호출마다 남기므로 회원별 스택트레이스는 생략
            log.warn("rating-refresh-failed memberId={} reason=solvedac-unavailable", memberV3Id);
            return tally.result(Outcome.FAILED);
        } catch (SolvedAcAuthException e) {
            log.error("rating-refresh-failed memberId={} reason=solvedac-auth — 클라이언트 자격 증명을 확인한다", memberV3Id, e);
            return tally.result(Outcome.AUTH_FAILED);
        } catch (RuntimeException e) {
            log.error("rating-refresh-failed memberId={}", memberV3Id, e);
            return tally.result(Outcome.FAILED);
        }
    }

    private RefreshResult refresh(RefreshTarget target, CallTally tally) {
        OffsetDateTime now = OffsetDateTime.now();
        try {
            SolvedAcUser user = solvedAcFacade.fetchUser(target.handle(), SolvedAcCallPurpose.BATCH);
            tally.countUser();
            if (recorder.recordIfSolvedCountUnchanged(target, user, now)) {
                return tally.result(Outcome.UNCHANGED);
            }
            SolvedActivityFeedReader.FeedRead feed = feedReader.read(
                    target.memberV3Id(), target.handle(), target.feedCursorEventId(), floorOf(target, now), tally);
            recorder.recordFeed(target, user, feed, now);
            return tally.result(Outcome.UPDATED);
        } catch (SolvedAcUserNotFoundException e) {
            recorder.recordHandleExpired(target, now);
            log.info("rating-handle-expired memberId={} handle={}", target.memberV3Id(), target.handle());
            return tally.result(Outcome.HANDLE_EXPIRED);
        }
    }

    /** 반영 하한. 학기 시작과 지금 - {@code backfillLimit} 중 늦은 쪽이며, 처음 갱신하는 회원도 더 오래된 풀이는 반영하지 않음 */
    Instant floorOf(RefreshTarget target, OffsetDateTime now) {
        Instant semesterStart =
                target.semesterStartDate().atStartOfDay(ZoneId.systemDefault()).toInstant();
        Instant backfillStart = now.toInstant().minus(properties.backfillLimit());
        return semesterStart.isAfter(backfillStart) ? semesterStart : backfillStart;
    }
}
