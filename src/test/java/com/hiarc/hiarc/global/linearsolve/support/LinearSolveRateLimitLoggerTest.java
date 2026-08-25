package com.hiarc.hiarc.global.linearsolve.support;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;

import ch.qos.logback.classic.Level;
import ch.qos.logback.classic.Logger;
import ch.qos.logback.classic.spi.ILoggingEvent;
import ch.qos.logback.core.read.ListAppender;
import java.util.List;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.slf4j.LoggerFactory;
import org.springframework.http.MediaType;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.RestClient;

/**
 * {@link LinearSolveRateLimitLogger} 단위 테스트.
 *
 * <p>이 컴포넌트의 산출물은 로그뿐이라 로그를 직접 관찰한다. 429 를 맞기 전에 경고가 나오는지가 존재 이유다.
 */
class LinearSolveRateLimitLoggerTest {

    private static final String URL = "https://partner.invalid/probe";

    private ListAppender<ILoggingEvent> appender;
    private Logger logger;

    @BeforeEach
    void attachAppender() {
        logger = (Logger) LoggerFactory.getLogger(LinearSolveRateLimitLogger.class);
        appender = new ListAppender<>();
        appender.start();
        logger.addAppender(appender);
    }

    @AfterEach
    void detachAppender() {
        logger.detachAppender(appender);
    }

    private void callWithRemainingHeader(String remaining) {
        RestClient.Builder builder = RestClient.builder().requestInterceptor(new LinearSolveRateLimitLogger());
        MockRestServiceServer server = MockRestServiceServer.bindTo(builder).build();
        var response = withSuccess("ok", MediaType.TEXT_PLAIN);
        if (remaining != null) {
            response = response.header(LinearSolveErrorHandler.RATE_LIMIT_REMAINING_HEADER, remaining);
        }
        server.expect(requestTo(URL)).andRespond(response);

        builder.build().get().uri(URL).retrieve().body(String.class);
        server.verify();
    }

    private List<ILoggingEvent> warnings() {
        return appender.list.stream()
                .filter(event -> event.getLevel() == Level.WARN)
                .toList();
    }

    @ParameterizedTest(name = "remaining={0}")
    @DisplayName("쿼터가 임계치 이하로 떨어지면 경고한다")
    @ValueSource(strings = {"0", "1", "10"})
    void warnsWhenQuotaIsLow(String remaining) {
        callWithRemainingHeader(remaining);

        assertThat(warnings()).singleElement().satisfies(event -> assertThat(event.getFormattedMessage())
                .contains("쿼터 소진 임박")
                .contains("remaining=" + remaining));
    }

    @Test
    @DisplayName("쿼터가 넉넉하면 조용히 지나간다")
    void staysQuietWhenQuotaIsHealthy() {
        callWithRemainingHeader("11");

        assertThat(warnings()).isEmpty();
    }

    @Test
    @DisplayName("헤더가 없거나 숫자가 아니어도 호출을 깨뜨리지 않는다 — 명세가 초안이라 헤더 형식이 달라질 수 있다")
    void toleratesMissingOrMalformedHeader() {
        assertThatCode(() -> callWithRemainingHeader(null)).doesNotThrowAnyException();
        assertThatCode(() -> callWithRemainingHeader("unknown")).doesNotThrowAnyException();

        assertThat(warnings()).isEmpty();
    }
}
