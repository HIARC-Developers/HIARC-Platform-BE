package com.hiarc.hiarc.global.actuator;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.hiarc.hiarc.support.IntegrationTestSupport;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.test.context.TestPropertySource;

/**
 * Actuator 헬스 엔드포인트 스모크.
 *
 * <p><b>이 테스트가 증명하지 못하는 것</b>: {@code WebSecurityConfig} 의 {@code /actuator/health} permitAll. 테스트는
 * {@code local} 프로필이라 {@code LocalWebSecurityConfig} 가 모든 경로를 permitAll 로 열어 두므로, permitAll 을 지워도
 * 이 테스트는 그대로 통과한다. 여기서 확인하는 것은 <b>엔드포인트가 배선돼 살아 있는지</b>까지다. {@code show-details: never} 도
 * 확인하지 못한다. 테스트 리소스의 {@code application.yml} 이 main 설정을 가려 Boot 기본값으로 돌기 때문이다. 배포 프로필의
 * 접근 허용과 상세 숨김은 dev 배포 후 인증 없이 {@code curl} 로 확인해야 한다.
 *
 * <p><b>redis·mail 헬스 인디케이터를 끄는 이유</b>: 테스트 환경에는 Redis 가 없고 SMTP 는 도달 불가능한 더미
 * (localhost:3025)라 두 인디케이터가 항상 DOWN 이고, 그러면 전체 상태가 DOWN 이 되어 503 이 돌아온다. 이는 테스트
 * 환경의 사정일 뿐 엔드포인트의 결함이 아니다. 운영에서는 두 의존성이 실제로 존재하며 <b>끄지 않는다</b> — 죽으면 헬스체크가
 * DOWN 으로 알려 주는 것이 맞다.
 */
@TestPropertySource(properties = {"management.health.redis.enabled=false", "management.health.mail.enabled=false"})
class HealthEndpointTest extends IntegrationTestSupport {

    @Test
    @DisplayName("GET /actuator/health 는 200 UP 을 돌려준다")
    void healthEndpointIsUp() throws Exception {
        mockMvc.perform(get("/actuator/health"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("UP"));
    }
}
