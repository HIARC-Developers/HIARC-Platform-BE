package com.hiarc.hiarc.global.linearsolve.api;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.content;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.method;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withStatus;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;

import com.hiarc.hiarc.global.linearsolve.dto.JoinTeamRequest;
import com.hiarc.hiarc.global.linearsolve.dto.JoinTeamResponse;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.test.json.JsonCompareMode;

/** {@link LinearSolveTeamApi} 골든 페이로드 테스트. 명세서 §3.6 의 예시 JSON 을 그대로 쓴다. */
class LinearSolveTeamApiTest {

    @Test
    @DisplayName("POST /team/members/ — 본문이 정확히 {\"sub\":\"42\"} 이고 경로가 끝 슬래시로 끝난다")
    void sendsOnlySub() {
        LinearSolveApiTestSupport.Fixture fixture = LinearSolveApiTestSupport.newFixture();
        fixture.server()
                .expect(requestTo(LinearSolveApiTestSupport.BASE_URL + "/team/members/"))
                .andExpect(method(HttpMethod.POST))
                .andExpect(content().json("""
                        { "sub": "42" }
                        """, JsonCompareMode.STRICT))
                .andRespond(withSuccess("""
                        { "created": true, "team_member_count": 42 }
                        """, MediaType.APPLICATION_JSON));

        fixture.createClient(LinearSolveTeamApi.class).joinTeam(new JoinTeamRequest("42"));

        fixture.server().verify();
    }

    @Test
    @DisplayName("201 신규 가입 — created·team_member_count 를 읽고 쓰지 않는 user 는 무시한다")
    void readsCreatedResponse() {
        LinearSolveApiTestSupport.Fixture fixture = LinearSolveApiTestSupport.newFixture();
        fixture.server()
                .expect(requestTo(LinearSolveApiTestSupport.BASE_URL + "/team/members/"))
                .andRespond(withStatus(HttpStatus.CREATED)
                        .contentType(MediaType.APPLICATION_JSON)
                        .body("""
                                { "created": true,
                                  "user": { "sub": "42", "handle": "gildong", "tier": 13 },
                                  "team_member_count": 42 }
                                """));

        JoinTeamResponse response =
                fixture.createClient(LinearSolveTeamApi.class).joinTeam(new JoinTeamRequest("42"));

        assertThat(response.created()).isTrue();
        assertThat(response.teamMemberCount()).isEqualTo(42);
        fixture.server().verify();
    }

    @Test
    @DisplayName("200 이미 팀원 — created=false 로 무변경 성공을 받는다")
    void readsAlreadyMemberResponse() {
        LinearSolveApiTestSupport.Fixture fixture = LinearSolveApiTestSupport.newFixture();
        fixture.server()
                .expect(requestTo(LinearSolveApiTestSupport.BASE_URL + "/team/members/"))
                .andRespond(withSuccess("""
                        { "created": false,
                          "user": { "sub": "42", "handle": "gildong" },
                          "team_member_count": 41 }
                        """, MediaType.APPLICATION_JSON));

        JoinTeamResponse response =
                fixture.createClient(LinearSolveTeamApi.class).joinTeam(new JoinTeamRequest("42"));

        assertThat(response.created()).isFalse();
        assertThat(response.teamMemberCount()).isEqualTo(41);
        fixture.server().verify();
    }
}
