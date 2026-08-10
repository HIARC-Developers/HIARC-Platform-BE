package com.hiarc.hiarc.global.linearsolve.support;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;

import com.hiarc.hiarc.global.common.apiPayload.code.status.ErrorStatus;
import com.hiarc.hiarc.global.common.exception.GeneralException;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.springframework.http.HttpStatus;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.MediaType;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.test.web.client.response.MockRestResponseCreators;
import org.springframework.web.client.RestClient;
import tools.jackson.databind.json.JsonMapper;

/**
 * {@link LinearSolveErrorHandler} 단위 테스트.
 *
 * <p>실제 {@link RestClient} 에 {@code defaultStatusHandler} 로 물려, 운영에서와 같은 경로로 호출되게 한다.
 */
class LinearSolveErrorHandlerTest {

    private static final String URL = "https://partner.invalid/probe";

    /** 명세서 §3 의 오류 형식. */
    private static String errorBody(String code) {
        return """
                {"error": {"code": "%s", "message": "실패했습니다", "detail": {"field": "handles"}}}
                """.formatted(code);
    }

    private record Fixture(MockRestServiceServer server, RestClient client) {}

    private static Fixture newFixture() {
        RestClient.Builder builder = RestClient.builder()
                .defaultStatusHandler(
                        HttpStatusCode::isError,
                        new LinearSolveErrorHandler(JsonMapper.builder().build()));
        MockRestServiceServer server = MockRestServiceServer.bindTo(builder).build();
        return new Fixture(server, builder.build());
    }

    private static void call(Fixture fixture) {
        fixture.client().get().uri(URL).retrieve().body(String.class);
    }

    @ParameterizedTest(name = "{0} {1} → {2}")
    @DisplayName("명세서 §3 의 상태 코드를 ErrorStatus 로 매핑한다")
    @CsvSource({
        "401, invalid_token,       LINEARSOLVE_UNAUTHORIZED",
        "403, insufficient_scope,  LINEARSOLVE_FORBIDDEN",
        "404, not_found,           LINEARSOLVE_NOT_FOUND",
        "422, invalid_range,       LINEARSOLVE_INVALID_RANGE",
        "429, rate_limited,        LINEARSOLVE_RATE_LIMITED",
        "500, server_error,        LINEARSOLVE_API_ERROR",
    })
    void mapsStatusToErrorStatus(int status, String code, ErrorStatus expected) {
        Fixture fixture = newFixture();
        fixture.server()
                .expect(requestTo(URL))
                .andRespond(MockRestResponseCreators.withStatus(HttpStatus.valueOf(status))
                        .contentType(MediaType.APPLICATION_JSON)
                        .body(errorBody(code)));

        assertThatThrownBy(() -> call(fixture))
                .isInstanceOf(GeneralException.class)
                .extracting(e -> ((GeneralException) e).getCode())
                .isEqualTo(expected);
    }

    @Test
    @DisplayName("명세와 다른 형식의 바디여도 상태 코드만으로 매핑한다 (초안 명세 대비)")
    void toleratesUnexpectedBody() {
        Fixture fixture = newFixture();
        fixture.server()
                .expect(requestTo(URL))
                .andRespond(MockRestResponseCreators.withStatus(HttpStatus.BAD_GATEWAY)
                        .contentType(MediaType.TEXT_HTML)
                        .body("<html>nginx</html>"));

        assertThatThrownBy(() -> call(fixture))
                .isInstanceOf(GeneralException.class)
                .extracting(e -> ((GeneralException) e).getCode())
                .isEqualTo(ErrorStatus.LINEARSOLVE_API_ERROR);
    }

    @Test
    @DisplayName("바디가 비어 있어도 예외 없이 매핑한다")
    void toleratesEmptyBody() {
        Fixture fixture = newFixture();
        fixture.server()
                .expect(requestTo(URL))
                .andRespond(MockRestResponseCreators.withStatus(HttpStatus.UNAUTHORIZED));

        assertThatThrownBy(() -> call(fixture))
                .isInstanceOf(GeneralException.class)
                .extracting(e -> ((GeneralException) e).getCode())
                .isEqualTo(ErrorStatus.LINEARSOLVE_UNAUTHORIZED);
    }

    @Test
    @DisplayName("2xx 응답은 핸들러를 타지 않는다")
    void passesThroughSuccess() {
        Fixture fixture = newFixture();
        fixture.server()
                .expect(requestTo(URL))
                .andRespond(MockRestResponseCreators.withSuccess("ok", MediaType.TEXT_PLAIN));

        assertThat(fixture.client().get().uri(URL).retrieve().body(String.class))
                .isEqualTo("ok");
    }
}
