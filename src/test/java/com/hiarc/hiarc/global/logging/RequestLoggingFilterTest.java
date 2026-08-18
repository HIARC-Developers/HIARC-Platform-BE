package com.hiarc.hiarc.global.logging;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import ch.qos.logback.classic.Level;
import ch.qos.logback.classic.Logger;
import ch.qos.logback.classic.spi.ILoggingEvent;
import ch.qos.logback.core.read.ListAppender;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import java.nio.charset.StandardCharsets;
import java.util.List;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.slf4j.LoggerFactory;
import org.springframework.mock.web.MockFilterChain;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;

/**
 * {@link RequestLoggingFilter} 단위 테스트.
 *
 * <p>이 필터의 산출물은 로그 한 줄뿐이라 로그를 직접 관찰한다. 문구가 아니라 <b>필드 존재와 건수</b>를 고정한다 —
 * 문구를 단언하면 로그를 다듬을 때마다 테스트가 깨져 아무도 로그를 고치지 않게 된다.
 */
class RequestLoggingFilterTest {

    /** 본문 유출 회귀 방지용 표식. 실제 인증 코드·JWT 자리에 들어갈 종류의 문자열이다. */
    private static final String SECRET_BODY = "verification-code-424242";

    private final RequestLoggingFilter filter = new RequestLoggingFilter();

    private Logger logger;
    private ListAppender<ILoggingEvent> appender;

    @BeforeEach
    void attachAppender() {
        logger = (Logger) LoggerFactory.getLogger(RequestLoggingFilter.class);
        appender = new ListAppender<>();
        appender.start();
        logger.addAppender(appender);
    }

    @AfterEach
    void detachAppender() {
        logger.detachAppender(appender);
        appender.stop();
    }

    private List<ILoggingEvent> requestLines() {
        return appender.list.stream()
                .filter(event -> event.getFormattedMessage().startsWith("[REQUEST]"))
                .toList();
    }

    private ILoggingEvent onlyRequestLine() {
        assertThat(requestLines()).hasSize(1);
        return requestLines().getFirst();
    }

    @Test
    @DisplayName("정상 요청은 메서드·URI·상태·소요시간을 담은 한 줄을 INFO 로 남긴다")
    void logsSingleInfoLinePerRequest() throws Exception {
        MockHttpServletRequest request = new MockHttpServletRequest("GET", "/api/v1/studies/1");
        MockHttpServletResponse response = new MockHttpServletResponse();
        response.setStatus(200);

        filter.doFilter(request, response, new MockFilterChain());

        ILoggingEvent event = onlyRequestLine();
        assertThat(event.getLevel()).isEqualTo(Level.INFO);
        assertThat(event.getFormattedMessage())
                .contains("GET")
                .contains("/api/v1/studies/1")
                .contains("200")
                .containsPattern("\\(\\d+\\.\\d{3}s\\)");
    }

    @Test
    @DisplayName("쿼리 문자열이 있으면 query= 필드로 함께 남는다")
    void includesQueryStringWhenPresent() throws Exception {
        MockHttpServletRequest request = new MockHttpServletRequest("GET", "/api/v1/semesters");
        request.setQueryString("page=0&size=10");

        filter.doFilter(request, new MockHttpServletResponse(), new MockFilterChain());

        assertThat(onlyRequestLine().getFormattedMessage()).contains("query=page=0&size=10");
    }

    @Test
    @DisplayName("쿼리 문자열이 없으면 query= 필드를 붙이지 않는다")
    void omitsQueryFieldWhenAbsent() throws Exception {
        MockHttpServletRequest request = new MockHttpServletRequest("GET", "/api/v1/semesters");

        filter.doFilter(request, new MockHttpServletResponse(), new MockFilterChain());

        assertThat(onlyRequestLine().getFormattedMessage()).doesNotContain("query=");
    }

    @ParameterizedTest(name = "uri={0}")
    @DisplayName("제외 경로는 한 줄도 남기지 않는다 — 헬스체크·문서 폴링이 로그를 채우면 안 된다")
    @ValueSource(
            strings = {
                "/actuator/health",
                "/swagger-ui/index.html",
                "/v3/api-docs",
                "/v3/api-docs/swagger-config",
                "/favicon.ico"
            })
    void skipsExcludedPaths(String uri) throws Exception {
        MockHttpServletRequest request = new MockHttpServletRequest("GET", uri);

        filter.doFilter(request, new MockHttpServletResponse(), new MockFilterChain());

        assertThat(requestLines()).isEmpty();
    }

    @Test
    @DisplayName("체인이 예외를 던져도 한 줄은 남기고 예외는 그대로 위로 전파한다")
    void logsOnceAndRethrowsWhenChainFails() {
        MockHttpServletRequest request = new MockHttpServletRequest("POST", "/api/v1/studies");
        MockHttpServletResponse response = new MockHttpServletResponse();
        FilterChain failingChain = (req, res) -> {
            throw new ServletException("boom");
        };

        assertThatThrownBy(() -> filter.doFilter(request, response, failingChain))
                .isInstanceOf(ServletException.class)
                .hasMessage("boom");

        ILoggingEvent event = onlyRequestLine();
        // 예외로 빠져나간 요청에 200 을 찍으면 거짓말이 된다.
        assertThat(event.getFormattedMessage()).contains(RequestLoggingFilter.FAILED_STATUS);
    }

    @Test
    @DisplayName("요청 본문은 어떤 경우에도 로그에 담기지 않는다 — 인증 코드·JWT 유출 회귀 방지")
    void neverLogsRequestBody() throws Exception {
        MockHttpServletRequest request = new MockHttpServletRequest("POST", "/api/v1/email/verify");
        request.setContent(SECRET_BODY.getBytes(StandardCharsets.UTF_8));
        request.setContentType("application/json");

        filter.doFilter(request, new MockHttpServletResponse(), new MockFilterChain());

        assertThat(onlyRequestLine().getFormattedMessage()).doesNotContain(SECRET_BODY);
        // 본문 스트림을 읽지 않았으므로 뒤이은 핸들러가 그대로 읽을 수 있어야 한다.
        assertThat(request.getInputStream().readAllBytes())
                .asString(StandardCharsets.UTF_8)
                .isEqualTo(SECRET_BODY);
    }
}
