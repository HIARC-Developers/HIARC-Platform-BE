package com.hiarc.hiarc.global.linearsolve.api;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.method;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;

import com.hiarc.hiarc.global.linearsolve.dto.AssignmentListResponse;
import com.hiarc.hiarc.global.linearsolve.dto.ScoreboardResponse;
import java.time.OffsetDateTime;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;

/** {@link LinearSolveScoreboardApi} 골든 페이로드 테스트. 명세서 §4.3 의 예시 JSON 을 그대로 쓴다. */
class LinearSolveScoreboardApiTest {

    private static final String ASSIGNMENTS_PAYLOAD = """
            { "results": [
              { "id": "9f1c…", "title": "7월 4주차 필수", "kind": "practice",
                "study_id": "3a2e…", "status": "running",
                "starts_at": "2026-07-20T00:00:00+09:00",
                "ends_at": "2026-07-27T00:00:00+09:00", "problem_count": 3 }
            ] }
            """;

    private static final String SCOREBOARD_PAYLOAD = """
            {
              "assignment_id": "9f1c…",
              "total_problems": 3,
              "problems": [
                { "id": "c41a…", "slug": "two-sum-variants", "title": "A+B", "alias": "A" },
                { "id": "7b93…", "slug": "ls-original-3", "title": "자체 출제 문제", "alias": "B" }
              ],
              "users": {
                "gildong": { "solved_problems": ["c41a…"], "solved_count": 1 }
              },
              "generated_at": "2026-07-26T14:00:00+09:00"
            }
            """;

    @Test
    @DisplayName("GET /assignments — 과제 목록을 매핑한다")
    void getsAssignments() {
        LinearSolveApiTestSupport.Fixture fixture = LinearSolveApiTestSupport.newFixture();
        fixture.server()
                .expect(requestTo(LinearSolveApiTestSupport.BASE_URL + "/assignments/"))
                .andExpect(method(HttpMethod.GET))
                .andRespond(withSuccess(ASSIGNMENTS_PAYLOAD, MediaType.APPLICATION_JSON));

        AssignmentListResponse response =
                fixture.createClient(LinearSolveScoreboardApi.class).getAssignments();

        assertThat(response.results()).hasSize(1);
        var assignment = response.results().getFirst();
        assertThat(assignment.id()).isEqualTo("9f1c…");
        assertThat(assignment.studyId()).isEqualTo("3a2e…");
        assertThat(assignment.kind()).isEqualTo("practice");
        assertThat(assignment.status()).isEqualTo("running");
        assertThat(assignment.problemCount()).isEqualTo(3);
        assertThat(assignment.startsAt()).isEqualTo(OffsetDateTime.parse("2026-07-20T00:00:00+09:00"));
        fixture.server().verify();
    }

    @Test
    @DisplayName("GET /assignments/{id}/scoreboard — solved_problems 는 problems[].id 와 같은 키를 쓴다")
    void getsScoreboard() {
        LinearSolveApiTestSupport.Fixture fixture = LinearSolveApiTestSupport.newFixture();
        fixture.server()
                .expect(requestTo(LinearSolveApiTestSupport.BASE_URL + "/assignments/9f1c/scoreboard/"))
                .andExpect(method(HttpMethod.GET))
                .andRespond(withSuccess(SCOREBOARD_PAYLOAD, MediaType.APPLICATION_JSON));

        ScoreboardResponse response =
                fixture.createClient(LinearSolveScoreboardApi.class).getScoreboard("9f1c");

        assertThat(response.assignmentId()).isEqualTo("9f1c…");
        assertThat(response.totalProblems()).isEqualTo(3);
        assertThat(response.problems())
                .extracting("id", "slug", "alias")
                .containsExactly(
                        org.assertj.core.api.Assertions.tuple("c41a…", "two-sum-variants", "A"),
                        org.assertj.core.api.Assertions.tuple("7b93…", "ls-original-3", "B"));
        assertThat(response.users().get("gildong").solvedProblems())
                .containsExactly(response.problems().getFirst().id());
        assertThat(response.users().get("gildong").solvedCount()).isEqualTo(1);
        assertThat(response.generatedAt()).isEqualTo(OffsetDateTime.parse("2026-07-26T14:00:00+09:00"));
        fixture.server().verify();
    }
}
