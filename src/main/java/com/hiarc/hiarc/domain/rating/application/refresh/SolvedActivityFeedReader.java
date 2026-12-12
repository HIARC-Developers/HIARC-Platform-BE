package com.hiarc.hiarc.domain.rating.application.refresh;

import com.hiarc.hiarc.domain.rating.domain.SolvedActivity;
import com.hiarc.hiarc.global.properties.RatingRefreshProperties;
import com.hiarc.hiarc.global.solvedac.SolvedAcCallPurpose;
import com.hiarc.hiarc.global.solvedac.SolvedAcFacade;
import com.hiarc.hiarc.global.solvedac.SolvedAcFeedEvent;
import com.hiarc.hiarc.global.solvedac.SolvedAcFeedPage;
import com.hiarc.hiarc.global.solvedac.SolvedAcProblem;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Optional;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

/**
 * 회원의 solved.ac 활동 피드에서 아직 반영하지 않은 풀이 이벤트를 모은다.
 *
 * <p>피드는 최신순이다. {@code nextCursor} 를 다음 요청의 {@code before} 로 넘기며 읽다가 피드 커서 이하의 이벤트나 반영 하한보다 오래된 이벤트에
 * 닿으면 멈춘다. 페이지는 회원당 상한까지만 읽고, 넘으면 읽은 데까지만 돌려주며 WARN 을 남긴다.
 *
 * <p>DB 에 쓰지 않는다. 요청 한도에 걸리면 {@code SolvedAcRateLimitedException} 이 그대로 올라가고, 호출자는 쓴 것이 없으므로 회원을 큐에 되돌리기만
 * 하면 된다.
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class SolvedActivityFeedReader {

    private static final String BOJ_JUDGE = "boj";

    private final SolvedAcFacade solvedAcFacade;
    private final RatingRefreshProperties properties;

    /**
     * @param memberV3Id 로그용 회원 번호
     * @param feedCursorEventId 지난번에 반영한 마지막 이벤트. 처음 갱신하는 회원이면 {@code null}
     * @param floor 반영 하한. 이보다 오래된 이벤트는 읽지 않는다
     * @param tally 응답을 받은 페이지마다 센다
     */
    public FeedRead read(long memberV3Id, String handle, Long feedCursorEventId, Instant floor, CallTally tally) {
        RatingRefreshProperties.Feed feed = properties.feed();
        List<SolvedAcFeedEvent> fresh = new ArrayList<>();
        String before = null;
        int pages = 0;
        boolean reachedEnd = false;
        while (pages < feed.maxPagesPerMember()) {
            SolvedAcFeedPage page =
                    solvedAcFacade.fetchActivityFeed(handle, before, feed.pageSize(), SolvedAcCallPurpose.BATCH);
            pages++;
            tally.countFeedPage();
            for (SolvedAcFeedEvent event : page.events()) {
                if (isAlreadyRead(event, feedCursorEventId)
                        || event.occurredAt().isBefore(floor)) {
                    reachedEnd = true;
                    break;
                }
                fresh.add(event);
            }
            if (reachedEnd || !page.hasNext()) {
                reachedEnd = true;
                break;
            }
            before = page.nextCursor();
        }
        if (!reachedEnd) {
            log.warn("rating-feed-truncated memberId={} pages={} — 피드 페이지 상한에 닿아 읽은 데까지만 반영한다", memberV3Id, pages);
        }
        return toFeedRead(fresh);
    }

    private static boolean isAlreadyRead(SolvedAcFeedEvent event, Long feedCursorEventId) {
        return feedCursorEventId != null && event.id() <= feedCursorEventId;
    }

    /** 최신순으로 모은 이벤트를 오래된 것부터 정렬한 풀이로 옮긴다. 커서는 유형과 무관하게 가장 최근 이벤트로 옮긴다. */
    private static FeedRead toFeedRead(List<SolvedAcFeedEvent> newestFirst) {
        if (newestFirst.isEmpty()) {
            return new FeedRead(List.of(), null, null);
        }
        SolvedAcFeedEvent newest = newestFirst.getFirst();
        List<SolvedActivity> activities = new ArrayList<>();
        for (SolvedAcFeedEvent event : newestFirst) {
            toActivity(event).ifPresent(activities::add);
        }
        Collections.reverse(activities);
        return new FeedRead(List.copyOf(activities), newest.id(), toOffsetDateTime(newest.occurredAt()));
    }

    private static Optional<SolvedActivity> toActivity(SolvedAcFeedEvent event) {
        SolvedActivity.Kind kind =
                switch (event.type()) {
                    case SOLVED -> SolvedActivity.Kind.SOLVED;
                    case UNSOLVED -> SolvedActivity.Kind.UNSOLVED;
                    default -> null;
                };
        // 문제가 비어 온 이벤트(지워지거나 가려진 문제)는 점수를 매기지 않고 커서만 넘긴다.
        if (kind == null || event.problem() == null) {
            return Optional.empty();
        }
        SolvedAcProblem problem = event.problem();
        return Optional.of(new SolvedActivity(
                kind,
                event.id(),
                toOffsetDateTime(event.occurredAt()),
                problem.problemId(),
                problem.subId(),
                problem.level(),
                problem.givesNoRating(),
                bojProblemIdOf(problem)));
    }

    /** BOJ 항목의 문제 번호. 부분 문제거나 숫자가 아니면 BOJ 번호로 보지 않는다. */
    private static Integer bojProblemIdOf(SolvedAcProblem problem) {
        for (SolvedAcProblem.JudgeId judgeId : problem.judgeIds()) {
            if (!BOJ_JUDGE.equals(judgeId.ojId()) || !judgeId.subId().isEmpty()) {
                continue;
            }
            try {
                return Integer.valueOf(judgeId.problemId());
            } catch (NumberFormatException e) {
                return null;
            }
        }
        return null;
    }

    private static OffsetDateTime toOffsetDateTime(Instant instant) {
        return instant.atZone(ZoneId.systemDefault()).toOffsetDateTime();
    }

    /**
     * 피드에서 새로 읽은 것.
     *
     * @param activities 점수에 반영할 풀이. 오래된 것부터
     * @param newestEventId 새로 읽은 이벤트 중 가장 최근 것. 새 이벤트가 없으면 {@code null}
     * @param newestOccurredAt 그 이벤트의 시각
     */
    public record FeedRead(List<SolvedActivity> activities, Long newestEventId, OffsetDateTime newestOccurredAt) {}
}
