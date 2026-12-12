package com.hiarc.hiarc.global.solvedac.support;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withStatus;

import ch.qos.logback.classic.Level;
import ch.qos.logback.classic.Logger;
import ch.qos.logback.classic.spi.ILoggingEvent;
import ch.qos.logback.core.read.ListAppender;
import com.hiarc.hiarc.global.common.apiPayload.code.status.ErrorStatus;
import com.hiarc.hiarc.global.solvedac.exception.SolvedAcAuthException;
import com.hiarc.hiarc.global.solvedac.exception.SolvedAcException;
import com.hiarc.hiarc.global.solvedac.exception.SolvedAcRateLimitedException;
import com.hiarc.hiarc.global.solvedac.exception.SolvedAcUnavailableException;
import com.hiarc.hiarc.global.solvedac.exception.SolvedAcUserNotFoundException;
import java.time.Duration;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.MediaType;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.test.web.client.response.DefaultResponseCreator;
import org.springframework.web.client.RestClient;
import tools.jackson.databind.json.JsonMapper;

/**
 * {@link SolvedAcErrorHandler} 단위 테스트.
 *
 * <p>실제 {@link RestClient} 에 {@code defaultStatusHandler} 로 물려 운영과 같은 경로로 호출되게 한다.
 */
class SolvedAcErrorHandlerTest {

    private static final String URL = "https://solvedac.invalid/api/v4/users/gildong";

    private ListAppender<ILoggingEvent> appender;
    private Logger logger;

    @BeforeEach
    void attachAppender() {
        logger = (Logger) LoggerFactory.getLogger(SolvedAcErrorHandler.class);
        appender = new ListAppender<>();
        appender.start();
        logger.addAppender(appender);
    }

    @AfterEach
    void detachAppender() {
        logger.detachAppender(appender);
    }

    /** solved.ac 오류 봉투. */
    private static DefaultResponseCreator envelope(HttpStatus status, String code) {
        return withStatus(status).contentType(MediaType.APPLICATION_JSON).body("""
                        {"error": {"code": "%s", "message": "실패했습니다", "details": {"limit": 8}}}
                        """.formatted(code));
    }

    private static void call(DefaultResponseCreator response) {
        RestClient.Builder builder = RestClient.builder()
                .defaultStatusHandler(
                        HttpStatusCode::isError,
                        new SolvedAcErrorHandler(JsonMapper.builder().build()));
        MockRestServiceServer server = MockRestServiceServer.bindTo(builder).build();
        server.expect(requestTo(URL)).andRespond(response);
        builder.build().get().uri(URL).retrieve().body(String.class);
    }

    private ILoggingEvent onlyLog() {
        assertThat(appender.list).hasSize(1);
        return appender.list.getFirst();
    }

    @Test
    @DisplayName("오류 봉투가 붙은 404 는 사용자 없음이다")
    void notFoundWithEnvelope() {
        assertThatThrownBy(() -> call(envelope(HttpStatus.NOT_FOUND, "USER_NOT_FOUND")))
                .isInstanceOf(SolvedAcUserNotFoundException.class)
                .extracting(e -> ((SolvedAcException) e).getCode())
                .isEqualTo(ErrorStatus.SOLVEDAC_USER_NOT_FOUND);
        assertThat(onlyLog().getLevel()).isEqualTo(Level.INFO);
    }

    @Test
    @DisplayName("봉투 없는 404 는 사용자 없음이 아니라 경로·프록시 문제로 본다")
    void notFoundWithoutEnvelope() {
        DefaultResponseCreator html = withStatus(HttpStatus.NOT_FOUND)
                .contentType(MediaType.TEXT_HTML)
                .body("<html><body>Not Found</body></html>");

        assertThatThrownBy(() -> call(html)).isInstanceOf(SolvedAcUnavailableException.class);
        assertThat(onlyLog().getFormattedMessage())
                .contains("오류 봉투가 아니다")
                .contains("contentType=text/html")
                .doesNotContain("Not Found</body>");
    }

    @Test
    @DisplayName("429 는 Retry-After 를 실은 요청 한도 예외다")
    void tooManyRequests() {
        DefaultResponseCreator tooMany =
                envelope(HttpStatus.TOO_MANY_REQUESTS, "RATE_LIMITED").header("Retry-After", "7");

        assertThatThrownBy(() -> call(tooMany)).isInstanceOfSatisfying(SolvedAcRateLimitedException.class, e -> {
            assertThat(e.getRetryAfter()).isEqualTo(Duration.ofSeconds(7));
            assertThat(e.getCode()).isEqualTo(ErrorStatus.SOLVEDAC_RATE_LIMITED);
        });
        assertThat(onlyLog().getLevel()).isEqualTo(Level.WARN);
    }

    @Test
    @DisplayName("Retry-After 가 없는 429 는 기본 1초를 싣는다")
    void tooManyRequestsWithoutHeader() {
        assertThatThrownBy(() -> call(withStatus(HttpStatus.TOO_MANY_REQUESTS)))
                .isInstanceOfSatisfying(SolvedAcRateLimitedException.class, e -> assertThat(e.getRetryAfter())
                        .isEqualTo(SolvedAcRetryAfter.FALLBACK));
    }

    @ParameterizedTest(name = "{0}")
    @DisplayName("401·403 은 클라이언트 설정 문제라 ERROR 로 남기고 인증 예외로 바꾼다")
    @ValueSource(ints = {401, 403})
    void authFailures(int status) {
        assertThatThrownBy(() -> call(envelope(HttpStatus.valueOf(status), "INVALID_CLIENT")))
                .isInstanceOf(SolvedAcAuthException.class)
                .extracting(e -> ((SolvedAcException) e).getCode())
                .isEqualTo(ErrorStatus.SOLVEDAC_AUTH_FAILED);
        assertThat(onlyLog().getLevel()).isEqualTo(Level.ERROR);
    }

    @ParameterizedTest(name = "{0}")
    @DisplayName("그 밖의 4xx·5xx 는 다음 주기에 다시 시도할 장애다")
    @ValueSource(ints = {400, 409, 500, 502, 503})
    void otherFailures(int status) {
        assertThatThrownBy(() -> call(envelope(HttpStatus.valueOf(status), "SOMETHING")))
                .isInstanceOf(SolvedAcUnavailableException.class)
                .extracting(e -> ((SolvedAcException) e).getCode())
                .isEqualTo(ErrorStatus.SOLVEDAC_UNAVAILABLE);
        assertThat(onlyLog().getLevel()).isEqualTo(Level.WARN);
    }

    @Test
    @DisplayName("로그에는 봉투의 code·message 만 남기고 본문 원문은 남기지 않는다")
    void logsSummaryNotBody() {
        assertThatThrownBy(() -> call(envelope(HttpStatus.BAD_GATEWAY, "UPSTREAM")))
                .isInstanceOf(SolvedAcUnavailableException.class);

        assertThat(onlyLog().getFormattedMessage()).contains("UPSTREAM: 실패했습니다").doesNotContain("details");
    }
}
