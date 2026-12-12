package com.hiarc.hiarc.domain.rating.application.refresh;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.hiarc.hiarc.domain.rating.domain.SolvedActivity;
import com.hiarc.hiarc.global.properties.RatingRefreshProperties;
import com.hiarc.hiarc.global.solvedac.SolvedAcCallPurpose;
import com.hiarc.hiarc.global.solvedac.SolvedAcFacade;
import com.hiarc.hiarc.global.solvedac.SolvedAcFeedEvent;
import com.hiarc.hiarc.global.solvedac.SolvedAcFeedEvent.Type;
import com.hiarc.hiarc.global.solvedac.SolvedAcFeedPage;
import com.hiarc.hiarc.global.solvedac.SolvedAcProblem;
import com.hiarc.hiarc.global.solvedac.exception.SolvedAcRateLimitedException;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import org.assertj.core.groups.Tuple;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class SolvedActivityFeedReaderTest {

    private static final String HANDLE = "alpha";
    private static final Instant NOW = Instant.parse("2026-12-12T12:00:00Z");
    private static final Instant FLOOR = NOW.minus(Duration.ofDays(7));

    private final SolvedAcFacade facade = mock(SolvedAcFacade.class);
    private final SolvedActivityFeedReader reader = new SolvedActivityFeedReader(
            facade,
            new RatingRefreshProperties(
                    new RatingRefreshProperties.Queue("-", Duration.ofHours(1)),
                    new RatingRefreshProperties.Feed(3, 2),
                    Duration.ofDays(7)));

    private static SolvedAcFeedEvent solved(long id, Instant at, int problemId, int level) {
        return new SolvedAcFeedEvent(
                id,
                Type.SOLVED,
                at,
                new SolvedAcProblem(
                        problemId,
                        "",
                        level,
                        false,
                        List.of(new SolvedAcProblem.JudgeId("boj", String.valueOf(problemId + 1000), ""))));
    }

    private static SolvedAcFeedEvent unsolved(long id, Instant at, int problemId) {
        return new SolvedAcFeedEvent(id, Type.UNSOLVED, at, new SolvedAcProblem(problemId, "", 5, false, List.of()));
    }

    private static SolvedAcFeedEvent vote(long id, Instant at) {
        return new SolvedAcFeedEvent(id, Type.VOTE, at, null);
    }

    private void page(String before, SolvedAcFeedPage page) {
        if (before == null) {
            when(facade.fetchActivityFeed(eq(HANDLE), isNull(), eq(3), eq(SolvedAcCallPurpose.BATCH)))
                    .thenReturn(page);
        } else {
            when(facade.fetchActivityFeed(HANDLE, before, 3, SolvedAcCallPurpose.BATCH))
                    .thenReturn(page);
        }
    }

    @Test
    @DisplayName("풀이를 오래된 것부터 옮기고 커서는 유형과 무관하게 가장 최근 이벤트로 잡는다")
    void mapsOldestFirst() {
        page(
                null,
                new SolvedAcFeedPage(
                        List.of(
                                vote(13, NOW.minusSeconds(10)),
                                unsolved(12, NOW.minusSeconds(20), 7),
                                solved(11, NOW.minusSeconds(30), 7, 10)),
                        null));
        CallTally tally = new CallTally();

        SolvedActivityFeedReader.FeedRead read = reader.read(1L, HANDLE, null, FLOOR, tally);

        assertThat(read.activities())
                .extracting(SolvedActivity::eventId, SolvedActivity::kind)
                .containsExactly(
                        Tuple.tuple(11L, SolvedActivity.Kind.SOLVED), Tuple.tuple(12L, SolvedActivity.Kind.UNSOLVED));
        assertThat(read.activities().getFirst().bojProblemId()).isEqualTo(1007);
        assertThat(read.activities().getFirst().level()).isEqualTo(10);
        assertThat(read.newestEventId()).isEqualTo(13L);
        assertThat(read.newestOccurredAt().toInstant()).isEqualTo(NOW.minusSeconds(10));
        assertThat(tally.feedPages()).isEqualTo(1);
    }

    @Test
    @DisplayName("피드 커서 이하의 이벤트에 닿으면 그 페이지에서 멈춘다")
    void stopsAtCursor() {
        page(
                null,
                new SolvedAcFeedPage(
                        List.of(solved(21, NOW.minusSeconds(10), 1, 5), solved(20, NOW.minusSeconds(20), 2, 5)), "c1"));

        SolvedActivityFeedReader.FeedRead read = reader.read(1L, HANDLE, 20L, FLOOR, new CallTally());

        assertThat(read.activities()).extracting(SolvedActivity::eventId).containsExactly(21L);
        verify(facade, times(1)).fetchActivityFeed(anyString(), any(), anyInt(), any());
    }

    @Test
    @DisplayName("반영 하한보다 오래된 이벤트에 닿으면 멈춘다")
    void stopsAtFloor() {
        page(
                null,
                new SolvedAcFeedPage(
                        List.of(
                                solved(31, NOW.minusSeconds(10), 1, 5),
                                solved(30, FLOOR.minusSeconds(1), 2, 5),
                                solved(29, FLOOR.minusSeconds(2), 3, 5)),
                        "c1"));

        SolvedActivityFeedReader.FeedRead read = reader.read(1L, HANDLE, null, FLOOR, new CallTally());

        assertThat(read.activities()).extracting(SolvedActivity::eventId).containsExactly(31L);
    }

    @Test
    @DisplayName("nextCursor 를 before 로 넘기며 다음 페이지를 읽는다")
    void followsNextCursor() {
        page(
                null,
                new SolvedAcFeedPage(
                        List.of(
                                solved(43, NOW.minusSeconds(10), 3, 5),
                                solved(42, NOW.minusSeconds(20), 2, 5),
                                solved(41, NOW.minusSeconds(30), 1, 5)),
                        "c1"));
        page("c1", new SolvedAcFeedPage(List.of(solved(40, NOW.minusSeconds(40), 4, 5)), null));
        CallTally tally = new CallTally();

        SolvedActivityFeedReader.FeedRead read = reader.read(1L, HANDLE, null, FLOOR, tally);

        assertThat(read.activities()).extracting(SolvedActivity::eventId).containsExactly(40L, 41L, 42L, 43L);
        assertThat(tally.feedPages()).isEqualTo(2);
    }

    @Test
    @DisplayName("페이지 상한에 닿으면 읽은 데까지만 돌려준다")
    void stopsAtMaxPages() {
        page(null, new SolvedAcFeedPage(List.of(solved(53, NOW.minusSeconds(10), 3, 5)), "c1"));
        page("c1", new SolvedAcFeedPage(List.of(solved(52, NOW.minusSeconds(20), 2, 5)), "c2"));

        SolvedActivityFeedReader.FeedRead read = reader.read(1L, HANDLE, null, FLOOR, new CallTally());

        assertThat(read.activities()).extracting(SolvedActivity::eventId).containsExactly(52L, 53L);
        verify(facade, never()).fetchActivityFeed(HANDLE, "c2", 3, SolvedAcCallPurpose.BATCH);
    }

    @Test
    @DisplayName("새 이벤트가 없으면 커서를 비워 돌려준다")
    void nothingNew() {
        page(null, new SolvedAcFeedPage(List.of(solved(60, NOW.minusSeconds(10), 1, 5)), null));

        SolvedActivityFeedReader.FeedRead read = reader.read(1L, HANDLE, 60L, FLOOR, new CallTally());

        assertThat(read.activities()).isEmpty();
        assertThat(read.newestEventId()).isNull();
    }

    @Test
    @DisplayName("문제가 비어 온 풀이 이벤트는 점수 없이 커서만 넘긴다")
    void skipsEventWithoutProblem() {
        page(null, new SolvedAcFeedPage(List.of(new SolvedAcFeedEvent(70, Type.SOLVED, NOW, null)), null));

        SolvedActivityFeedReader.FeedRead read = reader.read(1L, HANDLE, null, FLOOR, new CallTally());

        assertThat(read.activities()).isEmpty();
        assertThat(read.newestEventId()).isEqualTo(70L);
    }

    @Test
    @DisplayName("BOJ 항목이 없거나 부분 문제면 BOJ 번호를 비운다")
    void bojProblemIdOnlyForWholeBojProblem() {
        SolvedAcFeedEvent noBoj = new SolvedAcFeedEvent(
                81,
                Type.SOLVED,
                NOW.minusSeconds(10),
                new SolvedAcProblem(1, "", 5, false, List.of(new SolvedAcProblem.JudgeId("codeforces", "1000A", ""))));
        SolvedAcFeedEvent subProblem = new SolvedAcFeedEvent(
                80,
                Type.SOLVED,
                NOW.minusSeconds(20),
                new SolvedAcProblem(2, "a", 5, false, List.of(new SolvedAcProblem.JudgeId("boj", "1000", "a"))));
        page(null, new SolvedAcFeedPage(List.of(noBoj, subProblem), null));

        SolvedActivityFeedReader.FeedRead read = reader.read(1L, HANDLE, null, FLOOR, new CallTally());

        assertThat(read.activities()).extracting(SolvedActivity::bojProblemId).containsExactly(null, null);
        assertThat(read.activities().getFirst().subId()).isEqualTo("a");
    }

    @Test
    @DisplayName("요청 한도에 걸리면 예외를 그대로 올리고 그때까지 받은 페이지를 센다")
    void propagatesRateLimit() {
        page(null, new SolvedAcFeedPage(List.of(solved(93, NOW.minusSeconds(10), 3, 5)), "c1"));
        when(facade.fetchActivityFeed(HANDLE, "c1", 3, SolvedAcCallPurpose.BATCH))
                .thenThrow(new SolvedAcRateLimitedException(Duration.ofSeconds(1)));
        CallTally tally = new CallTally();

        assertThatThrownBy(() -> reader.read(1L, HANDLE, null, FLOOR, tally))
                .isInstanceOf(SolvedAcRateLimitedException.class);
        assertThat(tally.feedPages()).isEqualTo(1);
    }
}
