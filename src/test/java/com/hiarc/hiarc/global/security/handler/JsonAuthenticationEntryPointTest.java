package com.hiarc.hiarc.global.security.handler;

import static org.assertj.core.api.Assertions.assertThat;

import com.hiarc.hiarc.global.common.apiPayload.code.status.ErrorStatus;
import com.hiarc.hiarc.global.security.jwt.JwtAuthenticationFailure;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.security.authentication.InsufficientAuthenticationException;
import tools.jackson.databind.ObjectMapper;

/** {@link JsonAuthenticationEntryPoint}가 필터의 실패 사유에 따라 401 코드를 세분화하는지 검증한다. */
class JsonAuthenticationEntryPointTest {

    private final JsonAuthenticationEntryPoint entryPoint = new JsonAuthenticationEntryPoint(new ObjectMapper());

    @Test
    @DisplayName("실패 사유가 없으면 토큰 누락(AUTH4008)으로 응답한다")
    void withoutFailure_missingToken() throws Exception {
        MockHttpServletResponse response = new MockHttpServletResponse();

        entryPoint.commence(
                new MockHttpServletRequest(), response, new InsufficientAuthenticationException("anonymous"));

        assertThat(response.getStatus()).isEqualTo(401);
        assertThat(response.getContentAsString()).contains("AUTH4008");
    }

    @Test
    @DisplayName("필터가 만료를 기록했으면 EXPIRED_ACCESS_TOKEN(AUTH4003)으로 응답한다")
    void withExpiredFailure_expiredToken() throws Exception {
        MockHttpServletRequest request = new MockHttpServletRequest();
        JwtAuthenticationFailure.record(request, ErrorStatus.EXPIRED_ACCESS_TOKEN);
        MockHttpServletResponse response = new MockHttpServletResponse();

        entryPoint.commence(request, response, new InsufficientAuthenticationException("expired"));

        assertThat(response.getStatus()).isEqualTo(401);
        assertThat(response.getContentAsString()).contains("AUTH4003");
    }
}
