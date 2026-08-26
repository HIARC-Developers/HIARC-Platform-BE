package com.hiarc.hiarc.global.linearsolve.api;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.tuple;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.content;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.method;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;

import com.hiarc.hiarc.global.linearsolve.dto.PartnerUserResponse;
import com.hiarc.hiarc.global.linearsolve.dto.SolvedStatsRequest;
import com.hiarc.hiarc.global.linearsolve.dto.SolvedStatsResponse;
import java.time.OffsetDateTime;
import java.util.List;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;

/**
 * {@link LinearSolveUserApi} 골든 페이로드 테스트.
 *
 * <p>명세서 §4.1 · §4.2 의 예시 JSON 을 그대로 응답으로 돌려주고, URL · 메서드 · 요청 본문 · snake_case 매핑을 한 번에 고정한다. 명세가
 * 초안(v0.4)이라 필드가 바뀌면 여기가 먼저 깨져야 한다.
 */
class LinearSolveUserApiTest {

    // 명세서 §4.1 의 예시 응답 원문
    private static final String USER_PAYLOAD = """
            {
              "handle": "gildong",
              "tier": { "level": 13, "label": "Gold III", "rating": 1742 },
              "total_solved": 320,
              "updated_at": "2026-07-26T14:00:00+09:00"
            }
            """;

    // 명세서 §4.2 의 예시 응답 원문
    private static final String SOLVED_STATS_PAYLOAD = """
            {
              "from": "2026-07-26T13:50:00+09:00",
              "to":   "2026-07-26T14:00:00+09:00",
              "users": {
                "gildong": {
                  "total_solved": 3,
                  "problem_stats": [
                    { "tier": { "level": 11, "label": "Gold V" }, "solved": 2 },
                    { "tier": { "level": 8,  "label": "Silver III" }, "solved": 1 }
                  ]
                },
                "chulsoo": { "total_solved": 0, "problem_stats": [] }
              },
              "missing_handles": ["younghee"]
            }
            """;

    @Test
    @DisplayName("GET /users/{handle} — 티어 응답을 snake_case 그대로 매핑한다")
    void getsUser() {
        LinearSolveApiTestSupport.Fixture fixture = LinearSolveApiTestSupport.newFixture();
        fixture.server()
                .expect(requestTo(LinearSolveApiTestSupport.BASE_URL + "/users/gildong/"))
                .andExpect(method(HttpMethod.GET))
                .andRespond(withSuccess(USER_PAYLOAD, MediaType.APPLICATION_JSON));

        PartnerUserResponse user =
                fixture.createClient(LinearSolveUserApi.class).getUser("gildong");

        assertThat(user.handle()).isEqualTo("gildong");
        assertThat(user.tier().level()).isEqualTo(13);
        assertThat(user.tier().label()).isEqualTo("Gold III");
        assertThat(user.tier().rating()).isEqualTo(1742);
        assertThat(user.totalSolved()).isEqualTo(320);
        assertThat(user.updatedAt()).isEqualTo(OffsetDateTime.parse("2026-07-26T14:00:00+09:00"));
        fixture.server().verify();
    }

    @Test
    @DisplayName("GET /users?handles= — 핸들을 쉼표(%2C)로 이어 보내고, users 맵과 missing_handles 를 매핑한다")
    void getsUsersInBatch() {
        LinearSolveApiTestSupport.Fixture fixture = LinearSolveApiTestSupport.newFixture();
        // RestClient 는 파라미터 값의 쉼표를 %2C 로 인코딩한다. 명세서 §4.1 의 표기는 `?handles=a,b,c` 지만
        // 퍼센트 디코딩 후 서버가 받는 값은 동일한 "gildong,chulsoo" 다 — 인코딩된 형태를 계약으로 고정한다.
        //
        // 응답은 명세에 예시가 없어 2026-08-26 dev 실측 원문을 계약으로 고정한다(이슈 #189) —
        // solved-stats 와 같은 봉투이며 미확인 핸들은 missing_handles 로 내려온다.
        fixture.server()
                .expect(requestTo(LinearSolveApiTestSupport.BASE_URL + "/users/?handles=gildong%2Cchulsoo"))
                .andExpect(method(HttpMethod.GET))
                .andRespond(withSuccess(
                        "{\"users\": {\"gildong\": " + USER_PAYLOAD + "}, \"missing_handles\": [\"chulsoo\"]}",
                        MediaType.APPLICATION_JSON));

        var response = fixture.createClient(LinearSolveUserApi.class).getUsers("gildong,chulsoo");

        assertThat(response.users()).containsOnlyKeys("gildong");
        assertThat(response.users().get("gildong").handle()).isEqualTo("gildong");
        assertThat(response.users().get("gildong").tier().level()).isEqualTo(13);
        assertThat(response.missingHandles()).containsExactly("chulsoo");
        fixture.server().verify();
    }

    @Test
    @DisplayName("POST /users/solved-stats — 요청 본문을 snake_case · ISO-8601 로 직렬화한다")
    void serializesSolvedStatsRequest() {
        LinearSolveApiTestSupport.Fixture fixture = LinearSolveApiTestSupport.newFixture();
        fixture.server()
                .expect(requestTo(LinearSolveApiTestSupport.BASE_URL + "/users/solved-stats/"))
                .andExpect(method(HttpMethod.POST))
                .andExpect(content().json("""
                        {
                          "handles": ["gildong", "chulsoo"],
                          "from": "2026-07-26T13:50:00+09:00",
                          "to":   "2026-07-26T14:00:00+09:00",
                          "breakdown": "tier"
                        }
                        """))
                .andRespond(withSuccess(SOLVED_STATS_PAYLOAD, MediaType.APPLICATION_JSON));

        fixture.createClient(LinearSolveUserApi.class)
                .getSolvedStats(SolvedStatsRequest.withTierBreakdown(
                        List.of("gildong", "chulsoo"),
                        OffsetDateTime.parse("2026-07-26T13:50:00+09:00"),
                        OffsetDateTime.parse("2026-07-26T14:00:00+09:00")));

        fixture.server().verify();
    }

    @Test
    @DisplayName("POST /users/solved-stats — users 맵과 missing_handles 를 매핑한다")
    void mapsSolvedStatsResponse() {
        LinearSolveApiTestSupport.Fixture fixture = LinearSolveApiTestSupport.newFixture();
        fixture.server()
                .expect(requestTo(LinearSolveApiTestSupport.BASE_URL + "/users/solved-stats/"))
                .andRespond(withSuccess(SOLVED_STATS_PAYLOAD, MediaType.APPLICATION_JSON));

        SolvedStatsResponse response = fixture.createClient(LinearSolveUserApi.class)
                .getSolvedStats(SolvedStatsRequest.withTierBreakdown(
                        List.of("gildong"),
                        OffsetDateTime.parse("2026-07-26T13:50:00+09:00"),
                        OffsetDateTime.parse("2026-07-26T14:00:00+09:00")));

        assertThat(response.users()).containsOnlyKeys("gildong", "chulsoo");
        assertThat(response.users().get("gildong").totalSolved()).isEqualTo(3);
        assertThat(response.users().get("gildong").problemStats())
                .extracting(stat -> stat.tier().label(), stat -> stat.solved())
                .containsExactly(tuple("Gold V", 2), tuple("Silver III", 1));
        // 티어별 분해에는 rating 이 없다 — null 이어야 정상이다.
        assertThat(response.users()
                        .get("gildong")
                        .problemStats()
                        .getFirst()
                        .tier()
                        .rating())
                .isNull();
        assertThat(response.users().get("chulsoo").problemStats()).isEmpty();
        assertThat(response.missingHandles()).containsExactly("younghee");
        fixture.server().verify();
    }
}
