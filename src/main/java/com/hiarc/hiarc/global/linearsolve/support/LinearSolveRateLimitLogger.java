package com.hiarc.hiarc.global.linearsolve.support;

import java.io.IOException;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpRequest;
import org.springframework.http.client.ClientHttpRequestExecution;
import org.springframework.http.client.ClientHttpRequestInterceptor;
import org.springframework.http.client.ClientHttpResponse;
import org.springframework.stereotype.Component;

/**
 * 성공 응답의 {@code X-RateLimit-Remaining} 을 감시한다. 명세서 §3 — 파트너별 쿼터가 걸려 있다.
 *
 * <p>429 를 맞고 나서야 알아채면 이미 늦다. 쿼터가 바닥나기 전에 로그로 드러나야 폴링 주기를 조정할 수 있다. 429 자체의 처리는 {@link
 * LinearSolveErrorHandler} 가 맡는다.
 *
 * <p>헤더가 없거나 숫자가 아니면 조용히 넘어간다 — 명세가 초안이라 헤더 이름·형식이 달라질 수 있고, 그 때문에 정상 호출을 실패시킬 이유는 없다.
 */
@Slf4j
@Component
public class LinearSolveRateLimitLogger implements ClientHttpRequestInterceptor {

    /** 남은 쿼터가 이 값 이하로 떨어지면 경고한다. */
    static final int WARN_THRESHOLD = 10;

    @Override
    public ClientHttpResponse intercept(HttpRequest request, byte[] body, ClientHttpRequestExecution execution)
            throws IOException {
        ClientHttpResponse response = execution.execute(request, body);
        logIfLow(request, response.getHeaders().getFirst(LinearSolveErrorHandler.RATE_LIMIT_REMAINING_HEADER));
        return response;
    }

    private static void logIfLow(HttpRequest request, String remainingHeader) {
        if (remainingHeader == null) {
            return;
        }
        try {
            int remaining = Integer.parseInt(remainingHeader.trim());
            if (remaining <= WARN_THRESHOLD) {
                log.warn(
                        "LinearSolve 파트너 API 쿼터 소진 임박: remaining={} [{}] {}",
                        remaining,
                        request.getMethod(),
                        request.getURI());
            }
        } catch (NumberFormatException e) {
            log.debug("LinearSolve 레이트 리밋 헤더를 해석할 수 없다: {}", remainingHeader);
        }
    }
}
