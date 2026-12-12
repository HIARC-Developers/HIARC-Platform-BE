package com.hiarc.hiarc.global.solvedac.support;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withStatus;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;

import ch.qos.logback.classic.Level;
import ch.qos.logback.classic.Logger;
import ch.qos.logback.classic.spi.ILoggingEvent;
import ch.qos.logback.core.read.ListAppender;
import com.hiarc.hiarc.global.properties.SolvedAcProperties;
import com.hiarc.hiarc.global.solvedac.SolvedAcCallPurpose;
import java.time.Duration;
import java.util.List;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.test.web.client.response.DefaultResponseCreator;
import org.springframework.web.client.HttpClientErrorException;
import org.springframework.web.client.RestClient;

/**
 * {@link SolvedAcRateLimitInterceptor} 단위 테스트.
 *
 * <p>실제 {@link RestClient} 에 인터셉터를 물려 운영과 같은 경로로 응답을 통과시킨다. 오류 변환기는 붙이지 않는다 — 429 는 기본 상태 처리기가
 * 던지는 예외로 확인하고, 이 테스트는 리미터에 남은 효과만 본다.
 */
class SolvedAcRateLimitInterceptorTest {

    private static final String URL = "https://solvedac.invalid/api/v4/users/gildong";

    private final SolvedAcTestClock clock = new SolvedAcTestClock();
    private final SolvedAcRateLimiter limiter = clock.newLimiter(SolvedAcTestClock.DEFAULT_RATE_LIMIT);
    private final SolvedAcRateLimitInterceptor interceptor = new SolvedAcRateLimitInterceptor(
            limiter, new SolvedAcProperties("id", "secret", SolvedAcTestClock.DEFAULT_RATE_LIMIT));

    private ListAppender<ILoggingEvent> appender;
    private Logger logger;

    @BeforeEach
    void attachAppender() {
        logger = (Logger) LoggerFactory.getLogger(SolvedAcRateLimitInterceptor.class);
        appender = new ListAppender<>();
        appender.start();
        logger.addAppender(appender);
    }

    @AfterEach
    void detachAppender() {
        logger.detachAppender(appender);
    }

    private void call(DefaultResponseCreator response, String authorization) {
        RestClient.Builder builder = RestClient.builder().requestInterceptor(interceptor);
        MockRestServiceServer server = MockRestServiceServer.bindTo(builder).build();
        server.expect(requestTo(URL)).andRespond(response);

        RestClient.RequestHeadersSpec<?> request = builder.build().get().uri(URL);
        if (authorization != null) {
            request = request.header(HttpHeaders.AUTHORIZATION, authorization);
        }
        request.retrieve().toBodilessEntity();
        server.verify();
    }

    private static DefaultResponseCreator ok() {
        return withSuccess("{}", MediaType.APPLICATION_JSON);
    }

    @Test
    @DisplayName("X-RateLimit-Remaining 이 로컬 잔량보다 작으면 그 값으로 내린다")
    void lowersLocalBudget() {
        call(ok().header(SolvedAcRateLimitInterceptor.REMAINING_HEADER, "42"), null);

        assertThat(limiter.availableTokens()).isEqualTo(42);
    }

    @Test
    @DisplayName("X-RateLimit-Remaining 이 로컬 잔량보다 크면 올리지 않는다")
    void neverRaisesLocalBudget() {
        limiter.correctRemaining(100);

        call(ok().header(SolvedAcRateLimitInterceptor.REMAINING_HEADER, "590"), null);

        assertThat(limiter.availableTokens()).isEqualTo(100);
    }

    @Test
    @DisplayName("헤더가 없거나 숫자가 아니면 조용히 넘어간다")
    void ignoresMissingOrGarbageHeaders() {
        call(ok(), null);
        call(ok().header(SolvedAcRateLimitInterceptor.REMAINING_HEADER, "many"), null);

        assertThat(limiter.availableTokens()).isEqualTo(600);
    }

    @Test
    @DisplayName("429 를 받으면 Retry-After 동안 리미터를 멈춘다")
    void pausesOnTooManyRequests() {
        DefaultResponseCreator tooMany = withStatus(HttpStatus.TOO_MANY_REQUESTS)
                .header("Retry-After", "7")
                .header(SolvedAcRateLimitInterceptor.REMAINING_HEADER, "0");

        assertThatThrownBy(() -> call(tooMany, null)).isInstanceOf(HttpClientErrorException.TooManyRequests.class);

        // 정지하지 않았다면 6.999초 뒤에는 약 14유닛이 차 있어 통과한다. 통과하지 못하는 것은 Retry-After(7초) 정지 때문이다.
        clock.advance(Duration.ofMillis(6_999));
        assertThat(limiter.canAcquire(SolvedAcCallPurpose.INTERACTIVE)).isFalse();
        clock.advance(Duration.ofMillis(1));
        assertThat(limiter.canAcquire(SolvedAcCallPurpose.INTERACTIVE)).isTrue();
    }

    @Test
    @DisplayName("터무니없이 긴 Retry-After 도 예외 없이 상한(1시간)만큼 멈춘다")
    void capsAbsurdRetryAfter() {
        DefaultResponseCreator tooMany =
                withStatus(HttpStatus.TOO_MANY_REQUESTS).header("Retry-After", "9999999999");

        assertThatThrownBy(() -> call(tooMany, null)).isInstanceOf(HttpClientErrorException.TooManyRequests.class);

        clock.advance(SolvedAcRetryAfter.MAX.minusMillis(1));
        assertThat(limiter.canAcquire(SolvedAcCallPurpose.INTERACTIVE)).isFalse();
        clock.advance(Duration.ofMillis(1));
        assertThat(limiter.canAcquire(SolvedAcCallPurpose.INTERACTIVE)).isTrue();
    }

    @Test
    @DisplayName("사용자 토큰 요청은 잔량 보정도 429 정지도 하지 않는다")
    void ignoresUserTokenRequests() {
        call(ok().header(SolvedAcRateLimitInterceptor.REMAINING_HEADER, "3"), "Bearer user-token");

        DefaultResponseCreator tooMany = withStatus(HttpStatus.TOO_MANY_REQUESTS)
                .header("Retry-After", "60")
                .header(SolvedAcRateLimitInterceptor.REMAINING_HEADER, "0");
        assertThatThrownBy(() -> call(tooMany, "Bearer user-token"))
                .isInstanceOf(HttpClientErrorException.TooManyRequests.class);

        assertThat(limiter.availableTokens()).isEqualTo(600);
        assertThat(limiter.canAcquire(SolvedAcCallPurpose.BATCH)).isTrue();
    }

    @Test
    @DisplayName("X-RateLimit-Limit 은 처음 보거나 바뀔 때 한 번만 기록하고, 설정과 다르면 WARN 이다")
    void reportsLimitOnceAndWarnsOnMismatch() {
        call(ok().header(SolvedAcRateLimitInterceptor.LIMIT_HEADER, "600"), null);
        call(ok().header(SolvedAcRateLimitInterceptor.LIMIT_HEADER, "600"), null);
        call(ok().header(SolvedAcRateLimitInterceptor.LIMIT_HEADER, "1200"), null);

        List<ILoggingEvent> events = appender.list.stream()
                .filter(event -> event.getLevel().isGreaterOrEqual(Level.INFO))
                .toList();
        assertThat(events).hasSize(2);
        assertThat(events.get(0).getLevel()).isEqualTo(Level.INFO);
        assertThat(events.get(0).getFormattedMessage()).contains("X-RateLimit-Limit=600");
        assertThat(events.get(1).getLevel()).isEqualTo(Level.WARN);
        assertThat(events.get(1).getFormattedMessage()).contains("X-RateLimit-Limit=1200", "capacity=600");
    }
}
