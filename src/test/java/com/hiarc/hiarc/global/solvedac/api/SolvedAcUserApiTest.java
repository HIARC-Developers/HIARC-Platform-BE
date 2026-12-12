package com.hiarc.hiarc.global.solvedac.api;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.header;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.headerDoesNotExist;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.method;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withStatus;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;

import com.hiarc.hiarc.global.solvedac.SolvedAcCallPurpose;
import com.hiarc.hiarc.global.solvedac.dto.SolvedAcActivityFeedResponse;
import com.hiarc.hiarc.global.solvedac.dto.SolvedAcMeResponse;
import com.hiarc.hiarc.global.solvedac.dto.SolvedAcUserResponse;
import com.hiarc.hiarc.global.solvedac.exception.SolvedAcAuthException;
import com.hiarc.hiarc.global.solvedac.exception.SolvedAcRateLimitedException;
import com.hiarc.hiarc.global.solvedac.exception.SolvedAcUserNotFoundException;
import java.time.Duration;
import java.util.List;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;

/**
 * {@link SolvedAcUserApi} 골든 페이로드 테스트.
 *
 * <p>solved.ac API v4 레퍼런스의 응답 스키마 모양 그대로(쓰지 않는 필드 포함) 돌려주고 경로·헤더·매핑을 고정한다. 빌더에는 운영과 같은 설정이 붙어
 * 있어 클라이언트 헤더 두 개와 오류 변환도 함께 검증된다.
 */
class SolvedAcUserApiTest {

    private static final String USERS = SolvedAcApiTestSupport.BASE_URL + "/api/v4/users/";

    // GET /api/v4/users/{handle} — 쓰지 않는 필드가 섞여 있어도 무시되어야 한다. 값은 모두 가짜다.
    private static final String USER_PAYLOAD = """
            {
              "id": 123456,
              "handle": "gildong",
              "tier": 13,
              "profileImageUrl": null,
              "bio": "",
              "rating": 1520,
              "solvedCount": 321,
              "voteCount": 4,
              "reputation": 0,
              "maxStreak": 30,
              "currentStreak": 2,
              "streakVacation": null,
              "noRatingSolvedCount": 3,
              "ojAccounts": [
                { "ojId": "boj", "ojName": "Baekjoon", "handle": "gildong", "profileUrl": null,
                  "logoUrl": null, "logoDarkUrl": null, "verified": true }
              ],
              "affiliations": [],
              "class": 3,
              "metadata": { "countryCode": "KR", "pronouns": null, "name": null, "nameNative": null, "birthday": null }
            }
            """;

    // GET /api/v4/users/{handle}/activity/feed — 문제 이벤트와 문제 없는 이벤트를 섞는다.
    private static final String FEED_PAYLOAD = """
            {
              "events": [
                {
                  "id": 9012,
                  "type": "solved",
                  "occurredAt": "2026-03-01T12:34:56.000Z",
                  "problem": {
                    "problemId": 1000,
                    "subId": "",
                    "judgeIds": [ { "ojId": "boj", "problemId": "1000", "subId": "", "solverCount": 300000 } ],
                    "level": 1,
                    "effectiveVoteCount": 100,
                    "givesNoRating": false,
                    "isStandard": true,
                    "titles": [ { "ojId": "boj", "language": "ko", "title": "A+B", "isOriginal": true, "latex": false, "html": false } ],
                    "userStatus": "solved"
                  },
                  "reason": null,
                  "milestone": null,
                  "payload": {},
                  "moment": null
                },
                {
                  "id": 9011,
                  "type": "tier",
                  "occurredAt": "2026-03-01T12:00:00.000Z",
                  "problem": null,
                  "reason": null,
                  "milestone": null,
                  "payload": { "tier": 13 },
                  "moment": { "slug": null }
                }
              ],
              "nextCursor": "9011"
            }
            """;

    private static String errorEnvelope(String code) {
        return """
                {"error": {"code": "%s", "message": "실패했습니다"}}
                """.formatted(code);
    }

    @Test
    @DisplayName("GET /users/{handle} — 클라이언트 헤더 두 개를 붙이고, 쓰는 필드만 매핑한다")
    void getsUser() {
        SolvedAcApiTestSupport.Fixture fixture = SolvedAcApiTestSupport.newFixture();
        fixture.server()
                .expect(requestTo(USERS + "gildong"))
                .andExpect(method(HttpMethod.GET))
                .andExpect(header("x-client-id", SolvedAcApiTestSupport.CLIENT_ID))
                .andExpect(header("x-client-secret", SolvedAcApiTestSupport.CLIENT_SECRET))
                .andExpect(headerDoesNotExist(HttpHeaders.AUTHORIZATION))
                .andRespond(withSuccess(USER_PAYLOAD, MediaType.APPLICATION_JSON));

        SolvedAcUserResponse user = fixture.createClient(SolvedAcUserApi.class).getUser("gildong");

        assertThat(user).isEqualTo(new SolvedAcUserResponse(123456L, "gildong", 13, 321));
        fixture.server().verify();
    }

    @Test
    @DisplayName("GET /me — 사용자 토큰을 Authorization 으로 보내고 클라이언트 헤더도 함께 붙인다")
    void getsMe() {
        SolvedAcApiTestSupport.Fixture fixture = SolvedAcApiTestSupport.newFixture();
        fixture.server()
                .expect(requestTo(SolvedAcApiTestSupport.BASE_URL + "/api/v4/me"))
                .andExpect(header(HttpHeaders.AUTHORIZATION, "Bearer user-access-token"))
                .andExpect(header("x-client-id", SolvedAcApiTestSupport.CLIENT_ID))
                .andExpect(header("x-client-secret", SolvedAcApiTestSupport.CLIENT_SECRET))
                .andRespond(withSuccess("{\"id\": 123456, \"handle\": \"gildong\"}", MediaType.APPLICATION_JSON));

        SolvedAcMeResponse me = fixture.createClient(SolvedAcUserApi.class).getMe("Bearer user-access-token");

        assertThat(me).isEqualTo(new SolvedAcMeResponse(123456L, "gildong"));
    }

    @Test
    @DisplayName("GET /activity/feed — 첫 페이지는 before 없이, 다음 페이지는 nextCursor 를 before 로 보낸다")
    void getsActivityFeedPages() {
        SolvedAcApiTestSupport.Fixture fixture = SolvedAcApiTestSupport.newFixture();
        fixture.server()
                .expect(requestTo(USERS + "gildong/activity/feed?limit=100"))
                .andRespond(withSuccess(FEED_PAYLOAD, MediaType.APPLICATION_JSON));
        fixture.server()
                .expect(requestTo(USERS + "gildong/activity/feed?before=9011&limit=100"))
                .andRespond(withSuccess("{\"events\": [], \"nextCursor\": null}", MediaType.APPLICATION_JSON));
        SolvedAcUserApi api = fixture.createClient(SolvedAcUserApi.class);

        SolvedAcActivityFeedResponse first = api.getActivityFeed("gildong", null, 100);
        SolvedAcActivityFeedResponse second = api.getActivityFeed("gildong", first.nextCursor(), 100);

        assertThat(first.nextCursor()).isEqualTo("9011");
        assertThat(first.events()).hasSize(2);
        SolvedAcActivityFeedResponse.Event solved = first.events().getFirst();
        assertThat(solved.id()).isEqualTo(9012L);
        assertThat(solved.type()).isEqualTo("solved");
        assertThat(solved.occurredAt()).isEqualTo("2026-03-01T12:34:56.000Z");
        assertThat(solved.problem())
                .isEqualTo(new SolvedAcActivityFeedResponse.Problem(
                        1000, "", List.of(new SolvedAcActivityFeedResponse.JudgeId("boj", "1000", "")), 1, false));
        assertThat(first.events().get(1).problem()).isNull();

        assertThat(second.events()).isEmpty();
        assertThat(second.nextCursor()).isNull();
        fixture.server().verify();
    }

    @Test
    @DisplayName("자격 증명이 비어 있으면 클라이언트 헤더를 붙이지 않는다")
    void omitsClientHeadersWithoutCredentials() {
        SolvedAcApiTestSupport.Fixture fixture = SolvedAcApiTestSupport.newFixture("", "");
        fixture.server()
                .expect(requestTo(USERS + "gildong"))
                .andExpect(headerDoesNotExist("x-client-id"))
                .andExpect(headerDoesNotExist("x-client-secret"))
                .andRespond(withStatus(HttpStatus.UNAUTHORIZED)
                        .contentType(MediaType.APPLICATION_JSON)
                        .body(errorEnvelope("INVALID_CLIENT")));

        assertThatThrownBy(() -> fixture.createClient(SolvedAcUserApi.class).getUser("gildong"))
                .isInstanceOf(SolvedAcAuthException.class);
    }

    @Test
    @DisplayName("404 는 사용자 없음 예외로 나온다")
    void mapsNotFound() {
        SolvedAcApiTestSupport.Fixture fixture = SolvedAcApiTestSupport.newFixture();
        fixture.server()
                .expect(requestTo(USERS + "renamed"))
                .andRespond(withStatus(HttpStatus.NOT_FOUND)
                        .contentType(MediaType.APPLICATION_JSON)
                        .body(errorEnvelope("NOT_FOUND")));

        assertThatThrownBy(() -> fixture.createClient(SolvedAcUserApi.class).getUser("renamed"))
                .isInstanceOf(SolvedAcUserNotFoundException.class);
    }

    @Test
    @DisplayName("429 는 요청 한도 예외로 나오고, 같은 응답으로 리미터가 Retry-After 동안 멈춘다")
    void mapsTooManyRequestsAndPausesLimiter() {
        SolvedAcApiTestSupport.Fixture fixture = SolvedAcApiTestSupport.newFixture();
        fixture.server()
                .expect(requestTo(USERS + "gildong"))
                .andRespond(withStatus(HttpStatus.TOO_MANY_REQUESTS)
                        .header("Retry-After", "3")
                        .header("X-RateLimit-Remaining", "0")
                        .contentType(MediaType.APPLICATION_JSON)
                        .body(errorEnvelope("RATE_LIMITED")));

        assertThatThrownBy(() -> fixture.createClient(SolvedAcUserApi.class).getUser("gildong"))
                .isInstanceOfSatisfying(SolvedAcRateLimitedException.class, e -> assertThat(e.getRetryAfter())
                        .isEqualTo(Duration.ofSeconds(3)));

        // 정지하지 않았다면 2.999초 뒤에는 약 6유닛이 차 있어 통과한다. 통과하지 못하는 것은 Retry-After(3초) 정지 때문이다.
        fixture.clock().advance(Duration.ofMillis(2_999));
        assertThat(fixture.limiter().canAcquire(SolvedAcCallPurpose.INTERACTIVE))
                .isFalse();
        fixture.clock().advance(Duration.ofMillis(1));
        assertThat(fixture.limiter().canAcquire(SolvedAcCallPurpose.INTERACTIVE))
                .isTrue();
    }
}
