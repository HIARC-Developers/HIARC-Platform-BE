package com.hiarc.hiarc.global.solvedac;

import static com.hiarc.hiarc.global.solvedac.SolvedAcCallPurpose.BATCH;
import static com.hiarc.hiarc.global.solvedac.SolvedAcCallPurpose.INTERACTIVE;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.assertj.core.api.Assertions.tuple;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.header;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withException;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;

import com.hiarc.hiarc.global.solvedac.api.SolvedAcApiTestSupport;
import com.hiarc.hiarc.global.solvedac.api.SolvedAcUserApi;
import com.hiarc.hiarc.global.solvedac.exception.SolvedAcRateLimitedException;
import com.hiarc.hiarc.global.solvedac.exception.SolvedAcUnavailableException;
import java.net.SocketTimeoutException;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;

/**
 * {@link SolvedAcFacade} 단위 테스트.
 *
 * <p>운영과 같은 설정을 붙인 프록시({@link SolvedAcApiTestSupport})와 가짜 시계 리미터로 돌린다. 응답 검증, 결과 타입 변환, 리미터 사용을 본다.
 */
class SolvedAcFacadeTest {

    private static final String BASE = SolvedAcApiTestSupport.BASE_URL + "/api/v4";

    private SolvedAcApiTestSupport.Fixture fixture;
    private SolvedAcFacade facade;

    @BeforeEach
    void setUp() {
        fixture = SolvedAcApiTestSupport.newFixture();
        facade = new SolvedAcFacade(fixture.createClient(SolvedAcUserApi.class), fixture.limiter());
    }

    private void respond(String url, String json) {
        fixture.server().expect(requestTo(url)).andRespond(withSuccess(json, MediaType.APPLICATION_JSON));
    }

    private static String feedOf(String... events) {
        return "{\"events\": [" + String.join(",", events) + "], \"nextCursor\": null}";
    }

    private static String solvedEvent(long id, String occurredAt, int level) {
        return """
                {"id": %d, "type": "solved", "occurredAt": "%s",
                 "problem": {"problemId": 1000, "subId": "", "level": %d, "givesNoRating": false, "isStandard": true,
                             "effectiveVoteCount": 1, "titles": [], "userStatus": "solved",
                             "judgeIds": [{"ojId": "boj", "problemId": "1000", "subId": "", "solverCount": null}]},
                 "reason": null, "milestone": null, "moment": null}
                """.formatted(id, occurredAt, level);
    }

    @Nested
    @DisplayName("fetchMe")
    class FetchMe {

        @Test
        @DisplayName("토큰을 Bearer 로 보내고, 사용자 토큰 요청이라 로컬 예산을 쓰지 않는다")
        void sendsBearerWithoutLocalBudget() {
            fixture.server()
                    .expect(requestTo(BASE + "/me"))
                    .andExpect(header(HttpHeaders.AUTHORIZATION, "Bearer access-token"))
                    .andRespond(withSuccess("{\"id\": 77, \"handle\": \"gildong\"}", MediaType.APPLICATION_JSON));

            SolvedAcAccount account = facade.fetchMe("access-token");

            assertThat(account).isEqualTo(new SolvedAcAccount(77, "gildong"));
            assertThat(fixture.limiter().availableTokens()).isEqualTo(600);
        }

        @Test
        @DisplayName("빈 토큰은 호출하지 않고 거절한다")
        void rejectsBlankToken() {
            assertThatThrownBy(() -> facade.fetchMe(" ")).isInstanceOf(IllegalArgumentException.class);
            fixture.server().verify();
        }

        @Test
        @DisplayName("handle 이 빠진 응답은 장애로 드러낸다")
        void rejectsMissingHandle() {
            respond(BASE + "/me", "{\"id\": 77}");

            assertThatThrownBy(() -> facade.fetchMe("access-token")).isInstanceOf(SolvedAcUnavailableException.class);
        }
    }

    @Nested
    @DisplayName("fetchUser")
    class FetchUser {

        @Test
        @DisplayName("티어와 푼 문제 수를 옮기고 로컬 예산을 1유닛 쓴다")
        void mapsUserAndConsumesBudget() {
            respond(
                    BASE + "/users/gildong",
                    "{\"id\": 7, \"handle\": \"gildong\", \"tier\": 31, \"solvedCount\": 2000}");

            SolvedAcUser user = facade.fetchUser("gildong", BATCH);

            assertThat(user).isEqualTo(new SolvedAcUser(7, "gildong", 31, 2000));
            assertThat(fixture.limiter().availableTokens()).isEqualTo(599);
        }

        @Test
        @DisplayName("tier 가 null 이면 Unrated(0)이다 — 명세가 정의한 값이다")
        void nullTierIsUnrated() {
            respond(BASE + "/users/newbie", "{\"id\": 8, \"handle\": \"newbie\", \"tier\": null, \"solvedCount\": 0}");

            assertThat(facade.fetchUser("newbie", BATCH).tier()).isZero();
        }

        @ParameterizedTest(name = "{0}")
        @DisplayName("필수 필드가 빠지거나 범위를 벗어난 응답은 기본값으로 메우지 않고 장애로 드러낸다")
        @ValueSource(
                strings = {
                    "{\"id\": 7, \"handle\": \"gildong\", \"tier\": 3}",
                    "{\"handle\": \"gildong\", \"tier\": 3, \"solvedCount\": 1}",
                    "{\"id\": 7, \"handle\": \"gildong\", \"tier\": 32, \"solvedCount\": 1}",
                    "{\"id\": 7, \"handle\": \"gildong\", \"tier\": -1, \"solvedCount\": 1}"
                })
        void rejectsInvalidUser(String json) {
            respond(BASE + "/users/gildong", json);

            assertThatThrownBy(() -> facade.fetchUser("gildong", BATCH))
                    .isInstanceOf(SolvedAcUnavailableException.class);
        }

        @Test
        @DisplayName("배치 호출이 이어지면 다음 슬롯까지 기다렸다가 나간다")
        void batchCallsWaitForSlot() {
            respond(BASE + "/users/a", "{\"id\": 1, \"handle\": \"a\", \"tier\": 1, \"solvedCount\": 1}");
            respond(BASE + "/users/b", "{\"id\": 2, \"handle\": \"b\", \"tier\": 1, \"solvedCount\": 1}");

            facade.fetchUser("a", BATCH);
            facade.fetchUser("b", BATCH);

            assertThat(fixture.clock().sleeps()).containsExactly(Duration.ofMillis(625));
        }

        @Test
        @DisplayName("리미터가 예산을 내주지 않으면 solved.ac 를 부르지 않고 실패한다")
        void doesNotCallWhenBudgetIsUnavailable() {
            fixture.limiter().pause(Duration.ofSeconds(30));

            assertThatThrownBy(() -> facade.fetchUser("gildong", INTERACTIVE))
                    .isInstanceOf(SolvedAcRateLimitedException.class);
            fixture.server().verify();
        }

        @Test
        @DisplayName("타임아웃은 원인을 담은 장애 예외가 된다")
        void timeoutIsUnavailable() {
            fixture.server()
                    .expect(requestTo(BASE + "/users/gildong"))
                    .andRespond(withException(new SocketTimeoutException("Read timed out")));

            assertThatThrownBy(() -> facade.fetchUser("gildong", BATCH))
                    .isInstanceOf(SolvedAcUnavailableException.class)
                    .hasRootCauseInstanceOf(SocketTimeoutException.class);
        }

        @Test
        @DisplayName("JSON 이 아닌 본문은 장애 예외가 된다")
        void unreadableBodyIsUnavailable() {
            respond(BASE + "/users/gildong", "{not json");

            assertThatThrownBy(() -> facade.fetchUser("gildong", BATCH))
                    .isInstanceOf(SolvedAcUnavailableException.class);
        }
    }

    @Nested
    @DisplayName("fetchActivityFeed")
    class FetchActivityFeed {

        @Test
        @DisplayName("이벤트를 결과 타입으로 옮긴다 — 시각은 Instant, 유형은 enum, 문제는 solved·unsolved 에만 싣는다")
        void mapsEvents() {
            String tierEvent = """
                    {"id": 11, "type": "tier", "occurredAt": "2026-03-01T21:00:00+09:00",
                     "problem": null, "reason": null, "milestone": null, "moment": null}
                    """;
            String futureType = """
                    {"id": 10, "type": "streakFreeze", "occurredAt": "2026-03-01T11:00:00Z",
                     "problem": null, "reason": null, "milestone": null, "moment": null}
                    """;
            fixture.server()
                    .expect(requestTo(BASE + "/users/gildong/activity/feed?limit=100"))
                    .andRespond(withSuccess(
                            "{\"events\": [" + solvedEvent(12, "2026-03-01T12:34:56.000Z", 15) + "," + tierEvent + ","
                                    + futureType + "], \"nextCursor\": \"10\"}",
                            MediaType.APPLICATION_JSON));

            SolvedAcFeedPage page = facade.fetchActivityFeed("gildong", null, 100, BATCH);

            assertThat(page.nextCursor()).isEqualTo("10");
            assertThat(page.hasNext()).isTrue();
            assertThat(page.events())
                    .extracting(SolvedAcFeedEvent::id, SolvedAcFeedEvent::type, SolvedAcFeedEvent::occurredAt)
                    .containsExactly(
                            tuple(12L, SolvedAcFeedEvent.Type.SOLVED, Instant.parse("2026-03-01T12:34:56Z")),
                            tuple(11L, SolvedAcFeedEvent.Type.TIER, Instant.parse("2026-03-01T12:00:00Z")),
                            tuple(10L, SolvedAcFeedEvent.Type.UNKNOWN, Instant.parse("2026-03-01T11:00:00Z")));
            assertThat(page.events().get(0).problem())
                    .isEqualTo(new SolvedAcProblem(
                            1000, "", 15, false, List.of(new SolvedAcProblem.JudgeId("boj", "1000", ""))));
            assertThat(page.events().get(1).problem()).isNull();
        }

        @Test
        @DisplayName("before 를 넘기면 쿼리에 붙고, 마지막 페이지면 hasNext 가 false 다")
        void passesCursor() {
            respond(BASE + "/users/gildong/activity/feed?before=10&limit=500", feedOf());

            SolvedAcFeedPage page = facade.fetchActivityFeed("gildong", "10", 500, BATCH);

            assertThat(page.events()).isEmpty();
            assertThat(page.hasNext()).isFalse();
        }

        @Test
        @DisplayName("problem 이 null 인 solved 이벤트는 명세가 허용하므로 문제 없이 넘긴다 — 커서가 그 이벤트를 넘어갈 수 있다")
        void passesSolvedWithoutProblem() {
            respond(
                    BASE + "/users/gildong/activity/feed?limit=100",
                    feedOf(
                            "{\"id\": 1, \"type\": \"solved\", \"occurredAt\": \"2026-03-01T00:00:00Z\", \"problem\": null}"));

            SolvedAcFeedPage page = facade.fetchActivityFeed("gildong", null, 100, BATCH);

            assertThat(page.events()).singleElement().satisfies(event -> {
                assertThat(event.id()).isEqualTo(1L);
                assertThat(event.type()).isEqualTo(SolvedAcFeedEvent.Type.SOLVED);
                assertThat(event.problem()).isNull();
            });
        }

        @Test
        @DisplayName("문제 level 이 0~30 밖이면 장애로 드러낸다")
        void rejectsOutOfRangeLevel() {
            respond(
                    BASE + "/users/gildong/activity/feed?limit=100",
                    feedOf(solvedEvent(1, "2026-03-01T00:00:00Z", 31)));

            assertThatThrownBy(() -> facade.fetchActivityFeed("gildong", null, 100, BATCH))
                    .isInstanceOf(SolvedAcUnavailableException.class);
        }

        @Test
        @DisplayName("시간대가 없는 occurredAt 은 짐작하지 않고 장애로 드러낸다")
        void rejectsOccurredAtWithoutOffset() {
            respond(BASE + "/users/gildong/activity/feed?limit=100", feedOf(solvedEvent(1, "2026-03-01T00:00:00", 3)));

            assertThatThrownBy(() -> facade.fetchActivityFeed("gildong", null, 100, BATCH))
                    .isInstanceOf(SolvedAcUnavailableException.class);
        }

        @ParameterizedTest(name = "limit={0}")
        @DisplayName("limit 은 1~500 이어야 하고, 벗어나면 호출하지 않는다")
        @ValueSource(ints = {0, 501})
        void rejectsLimitOutOfRange(int limit) {
            assertThatThrownBy(() -> facade.fetchActivityFeed("gildong", null, limit, BATCH))
                    .isInstanceOf(IllegalArgumentException.class);
            fixture.server().verify();
            assertThat(fixture.limiter().availableTokens()).isEqualTo(600);
        }
    }
}
