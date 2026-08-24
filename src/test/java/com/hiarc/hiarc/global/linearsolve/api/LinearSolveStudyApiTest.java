package com.hiarc.hiarc.global.linearsolve.api;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.content;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.method;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;

import com.hiarc.hiarc.global.linearsolve.dto.CreateStudyRequest;
import com.hiarc.hiarc.global.linearsolve.dto.CreateStudyResponse;
import com.hiarc.hiarc.global.linearsolve.dto.StudyGroupPayload;
import com.hiarc.hiarc.global.linearsolve.dto.StudyMemberPayload;
import com.hiarc.hiarc.global.linearsolve.dto.SyncStudyMembersRequest;
import com.hiarc.hiarc.global.linearsolve.dto.SyncStudyMembersResponse;
import java.util.List;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;

/** {@link LinearSolveStudyApi} 골든 페이로드 테스트. 명세서 §4.4 의 예시 JSON 을 그대로 쓴다. */
class LinearSolveStudyApiTest {

    private static CreateStudyRequest sampleRequest() {
        return new CreateStudyRequest(
                "hiarc-study-2026-2",
                "2026-2 알고리즘 스터디",
                "…",
                List.of(new StudyGroupPayload(
                        "g1",
                        "1조",
                        List.of(StudyMemberPayload.leader("gildong"), StudyMemberPayload.member("chulsoo")))));
    }

    @Test
    @DisplayName("POST /studies — external_id·description_md 를 snake_case 로 직렬화한다")
    void createsStudy() {
        LinearSolveApiTestSupport.Fixture fixture = LinearSolveApiTestSupport.newFixture();
        fixture.server()
                .expect(requestTo(LinearSolveApiTestSupport.BASE_URL + "/studies/"))
                .andExpect(method(HttpMethod.POST))
                .andExpect(content().json("""
                        {
                          "external_id": "hiarc-study-2026-2",
                          "title": "2026-2 알고리즘 스터디",
                          "description_md": "…",
                          "groups": [
                            { "external_id": "g1", "title": "1조",
                              "members": [
                                { "handle": "gildong", "role": "leader" },
                                { "handle": "chulsoo", "role": "member" }
                              ] }
                          ]
                        }
                        """))
                .andRespond(withSuccess("""
                        { "study_id": "3a2e…", "created": true,
                          "groups": [{ "external_id": "g1", "group_id": "8c7d…", "member_count": 2 }],
                          "unknown_handles": [], "ambiguous_handles": [] }
                        """, MediaType.APPLICATION_JSON));

        CreateStudyResponse response =
                fixture.createClient(LinearSolveStudyApi.class).createStudy(sampleRequest());

        assertThat(response.studyId()).isEqualTo("3a2e…");
        assertThat(response.created()).isTrue();
        assertThat(response.groups()).singleElement().satisfies(group -> {
            assertThat(group.externalId()).isEqualTo("g1");
            assertThat(group.groupId()).isEqualTo("8c7d…");
            assertThat(group.memberCount()).isEqualTo(2);
        });
        assertThat(response.unknownHandles()).isEmpty();
        assertThat(response.ambiguousHandles()).isEmpty();
        fixture.server().verify();
    }

    @Test
    @DisplayName("PUT /studies/{id}/members/ — 전체 명단을 보내고 unknown/ambiguous 핸들을 받는다")
    void syncsMembers() {
        LinearSolveApiTestSupport.Fixture fixture = LinearSolveApiTestSupport.newFixture();
        fixture.server()
                .expect(requestTo(LinearSolveApiTestSupport.BASE_URL + "/studies/3a2e/members/"))
                .andExpect(method(HttpMethod.PUT))
                .andRespond(withSuccess("""
                        { "groups": [{ "external_id": "g1", "group_id": "8c7d…", "member_count": 1 }],
                          "unknown_handles": ["nobody"],
                          "ambiguous_handles": ["otherteam"] }
                        """, MediaType.APPLICATION_JSON));

        SyncStudyMembersResponse response = fixture.createClient(LinearSolveStudyApi.class)
                .syncMembers(
                        "3a2e",
                        new SyncStudyMembersRequest(List.of(
                                new StudyGroupPayload("g1", "1조", List.of(StudyMemberPayload.leader("gildong"))))));

        assertThat(response.unknownHandles()).containsExactly("nobody");
        assertThat(response.ambiguousHandles()).containsExactly("otherteam");
        fixture.server().verify();
    }
}
