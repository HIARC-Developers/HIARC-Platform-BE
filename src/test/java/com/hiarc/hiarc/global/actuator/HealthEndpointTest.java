package com.hiarc.hiarc.global.actuator;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.hiarc.hiarc.support.IntegrationTestSupport;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/**
 * 엔드포인트 배선만 검증. local 프로필은 모든 경로를 열고 테스트 {@code application.yml} 은 main 설정을 가리므로,
 * 배포 프로필의 permitAll 과 {@code show-details: never} 는 dev 배포 후 인증 없이 {@code curl} 로 확인 필요
 */
class HealthEndpointTest extends IntegrationTestSupport {

    @Test
    @DisplayName("GET /actuator/health 는 200 UP 을 돌려준다")
    void healthEndpointIsUp() throws Exception {
        mockMvc.perform(get("/actuator/health"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("UP"));
    }
}
