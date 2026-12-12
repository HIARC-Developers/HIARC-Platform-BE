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
 * 회원 한 명의 레이팅을 solved.ac 기준으로 갱신한다. 읽기, solved.ac 호출, 도메인 호출, 저장만 하고 점수 규칙은 엔티티와 도메인 서비스에 있다.
 *
 * <ol>
 *   <li>{@code GET /users/{handle}} 으로 티어와 푼 문제 수를 받는다. {@code 404} 면 회원 쪽에 알리고 끝낸다.
 *   <li>푼 문제 수가 지난번과 같으면 티어와 갱신 시각만 반영하고 끝낸다. 처음 갱신하는 회원은 다음 단계로 간다.
 *   <li>활동 피드를 피드 커서나 반영 하한에 닿을 때까지 읽는다({@link SolvedActivityFeedReader}).
 *   <li>트랜잭션 하나에서 티어, 풀이 원장, 점수, 피드 커서, 푼 문제 수, 갱신 시각을 반영한다({@link MemberRatingRecorder}).
 * </ol>
 *
 * <p>solved.ac 호출을 모두 끝낸 뒤에만 DB 에 쓴다. 중간에 요청 한도에 걸리면 쓴 것이 없으므로 워커가 회원을 큐 맨 앞에 되돌리기만 하면 된다. 장애나
 * 타임아웃이면 되돌리지 않고 다음 주기에 다시 들어오게 둔다.
 *
 * <p>트랜잭션 부분을 {@link MemberRatingRecorder} 로 나눈 것은 스프링 프록시가 같은 객체 안의 호출에는 트랜잭션을 걸지 않기 때문이다.
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class MemberRatingRefresher {

    private final MemberRatingRecorder recorder;
    private final SolvedAcFacade solvedAcFacade;
    private final SolvedActivityFeedReader feedReader;
    private final RatingRefreshProperties properties;

    /** 예외를 던지지 않는다. 무슨 일이 있었는지는 결과로 알린다. */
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
            // 원인은 solved.ac 클라이언트가 호출마다 남겼다. 회원마다 스택트레이스를 다시 찍지 않는다.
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

    /** 반영 하한. 학기 시작과 지금 - 기간 중 늦은 쪽이다. 처음 갱신하는 회원도 이보다 오래된 풀이는 반영하지 않는다. */
    Instant floorOf(RefreshTarget target, OffsetDateTime now) {
        Instant semesterStart =
                target.semesterStartDate().atStartOfDay(ZoneId.systemDefault()).toInstant();
        Instant backfillStart = now.toInstant().minus(properties.backfillLimit());
        return semesterStart.isAfter(backfillStart) ? semesterStart : backfillStart;
    }
}
