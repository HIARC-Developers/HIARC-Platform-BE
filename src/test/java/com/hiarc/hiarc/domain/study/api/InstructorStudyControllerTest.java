package com.hiarc.hiarc.domain.study.api;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.hiarc.hiarc.support.IntegrationTestSupport;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;

/**
 * 과제 등록 요청 검증.
 *
 * <p>링크 형식은 보지 않지만 빈 링크는 저장하지 않는다. 요청 본문 검증에서 막히므로 스터디나 권한을 준비하지 않아도 된다.
 */
class InstructorStudyControllerTest extends IntegrationTestSupport {

    private static final String ASSIGNMENT_URL = "/studies/1/instructor/lecture/1/assignment";

    @Test
    @DisplayName("빈 문자열이나 공백만 있는 과제 링크는 400 COMMON400 으로 거절한다")
    void rejectsBlankAssignmentLinks() throws Exception {
        // given
        String body = "{\"requiredProblemUrl\":\"\",\"practiceProblemUrl\":\"   \",\"minProblemCount\":1}";

        // when & then
        mockMvc.perform(post(ASSIGNMENT_URL)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("COMMON400"));
    }
}
