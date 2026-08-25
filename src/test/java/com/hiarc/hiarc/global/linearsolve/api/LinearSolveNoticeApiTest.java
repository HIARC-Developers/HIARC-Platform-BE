package com.hiarc.hiarc.global.linearsolve.api;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.content;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.method;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withNoContent;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;

import com.hiarc.hiarc.global.linearsolve.dto.UpsertNoticeRequest;
import com.hiarc.hiarc.global.linearsolve.dto.UpsertNoticeResponse;
import java.time.OffsetDateTime;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;

/** {@link LinearSolveNoticeApi} 골든 페이로드 테스트. 명세서 §4.5 의 예시 JSON 을 그대로 쓴다. */
class LinearSolveNoticeApiTest {

    @Test
    @DisplayName("PUT /studies/{id}/notices/{externalId} — body_md·is_pinned·source_url 을 snake_case 로 보낸다")
    void upsertsNotice() {
        LinearSolveApiTestSupport.Fixture fixture = LinearSolveApiTestSupport.newFixture();
        fixture.server()
                .expect(requestTo(LinearSolveApiTestSupport.BASE_URL + "/studies/3a2e/notices/123/"))
                .andExpect(method(HttpMethod.PUT))
                .andExpect(content().json("""
                        {
                          "title": "8월 스터디 일정 안내",
                          "body_md": "## 일정\\n- 8/5 OT …",
                          "author_handle": "gildong",
                          "is_pinned": true,
                          "source_url": "https://hiarc-official.com/notices/123"
                        }
                        """))
                .andRespond(withSuccess("""
                        { "notice_id": "5d2f…", "created": false, "updated_at": "2026-07-26T14:00:00+09:00" }
                        """, MediaType.APPLICATION_JSON));

        UpsertNoticeResponse response = fixture.createClient(LinearSolveNoticeApi.class)
                .upsertNotice(
                        "3a2e",
                        "123",
                        new UpsertNoticeRequest(
                                "8월 스터디 일정 안내",
                                "## 일정\n- 8/5 OT …",
                                "gildong",
                                true,
                                "https://hiarc-official.com/notices/123"));

        assertThat(response.noticeId()).isEqualTo("5d2f…");
        assertThat(response.created()).isFalse();
        assertThat(response.updatedAt()).isEqualTo(OffsetDateTime.parse("2026-07-26T14:00:00+09:00"));
        assertThat(response.authorFallback()).isNull();
        fixture.server().verify();
    }

    @Test
    @DisplayName("author_fallback 이 오면 그대로 매핑한다 (작성자가 팀 주인으로 대체된 경우)")
    void mapsAuthorFallback() {
        LinearSolveApiTestSupport.Fixture fixture = LinearSolveApiTestSupport.newFixture();
        fixture.server()
                .expect(requestTo(LinearSolveApiTestSupport.BASE_URL + "/studies/3a2e/notices/123/"))
                .andRespond(withSuccess("""
                        { "notice_id": "5d2f…", "created": true, "updated_at": "2026-07-26T14:00:00+09:00",
                          "author_fallback": "handle_not_in_team" }
                        """, MediaType.APPLICATION_JSON));

        UpsertNoticeResponse response = fixture.createClient(LinearSolveNoticeApi.class)
                .upsertNotice("3a2e", "123", new UpsertNoticeRequest("제목", "본문", "outsider", false, null));

        assertThat(response.authorFallback()).isEqualTo("handle_not_in_team");
        fixture.server().verify();
    }

    @Test
    @DisplayName("DELETE /studies/{id}/notices/{externalId} — upsert 와 같은 경로로 삭제한다")
    void deletesNotice() {
        LinearSolveApiTestSupport.Fixture fixture = LinearSolveApiTestSupport.newFixture();
        fixture.server()
                .expect(requestTo(LinearSolveApiTestSupport.BASE_URL + "/studies/3a2e/notices/123/"))
                .andExpect(method(HttpMethod.DELETE))
                .andRespond(withNoContent());

        fixture.createClient(LinearSolveNoticeApi.class).deleteNotice("3a2e", "123");

        fixture.server().verify();
    }
}
