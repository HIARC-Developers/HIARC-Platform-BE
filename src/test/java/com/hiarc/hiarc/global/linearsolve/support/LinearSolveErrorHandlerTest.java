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
    @DisplayName("오류 봉투의 code 를 ErrorStatus 로 매핑한다")
    @CsvSource({
        "401, invalid_token,            LINEARSOLVE_UNAUTHORIZED",
        "403, insufficient_scope,       LINEARSOLVE_FORBIDDEN",
        "404, not_found,                LINEARSOLVE_NOT_FOUND",
        "422, invalid_range,            LINEARSOLVE_INVALID_RANGE",
        // 같은 422 라도 code 가 다르면 다른 의미다 — 이 구분이 없으면 기간 파라미터가 없는 호출에도
        // "조회 기간이 허용 범위를 벗어났습니다" 가 찍혀 원인을 가린다(v0.5.2 §3.6).
        "422, invalid_request,          LINEARSOLVE_INVALID_REQUEST",
        "409, group_title_conflict,     LINEARSOLVE_CONFLICT",
        "409, not_partner_managed,      LINEARSOLVE_CONFLICT",
        "409, already_in_another_team,  LINEARSOLVE_CONFLICT",
        "429, rate_limited,             LINEARSOLVE_RATE_LIMITED",
        "500, server_error,             LINEARSOLVE_API_ERROR",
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
    @DisplayName("모르는 code 는 상태 코드로 폴백한다 — 명세가 초안이라 값이 늘어날 수 있다")
    void fallsBackToStatusForUnknownCode() {
        Fixture fixture = newFixture();
        fixture.server()
                .expect(requestTo(URL))
                .andRespond(MockRestResponseCreators.withStatus(HttpStatus.FORBIDDEN)
                        .contentType(MediaType.APPLICATION_JSON)
                        .body(errorBody("some_future_code")));

        assertThatThrownBy(() -> call(fixture))
                .isInstanceOf(GeneralException.class)
                .extracting(e -> ((GeneralException) e).getCode())
                .isEqualTo(ErrorStatus.LINEARSOLVE_FORBIDDEN);
    }

    @Test
    @DisplayName("봉투가 아닌 4xx 는 라우팅 미스다 — NOT_FOUND 로 오표기하지 않는다")
    void nonEnvelopeClientErrorIsEndpointUnavailable() {
        // 2026-08-23 운영에서 POST /studies 가 실제로 받은 Django 기본 404 페이지다.
        Fixture fixture = newFixture();
        fixture.server()
                .expect(requestTo(URL))
                .andRespond(MockRestResponseCreators.withStatus(HttpStatus.NOT_FOUND)
                        .contentType(MediaType.TEXT_HTML)
                        .body("<!doctype html>\n"
                                + "<html lang=\"en\"><head><title>Not Found</title></head>\n"
                                + "<body><h1>Not Found</h1>"
                                + "<p>The requested resource was not found on this server.</p>"
                                + "</body></html>"));

        assertThatThrownBy(() -> call(fixture))
                .isInstanceOf(GeneralException.class)
                .extracting(e -> ((GeneralException) e).getCode())
                .isEqualTo(ErrorStatus.LINEARSOLVE_ENDPOINT_UNAVAILABLE);
    }

    @Test
    @DisplayName("봉투가 아니어도 5xx 는 상태 코드로 매핑한다 — 게이트웨이 일시 장애는 재시도가 옳다")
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
    @DisplayName("바디가 비어 있으면 상태 코드로 매핑한다 — 401 을 재시도 불가로 돌리면 토큰 재발급이 끊긴다")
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
