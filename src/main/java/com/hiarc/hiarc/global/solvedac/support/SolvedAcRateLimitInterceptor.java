package com.hiarc.hiarc.global.solvedac.support;

import com.hiarc.hiarc.global.properties.SolvedAcProperties;
import java.io.IOException;
import java.time.Duration;
import java.time.Instant;
import java.util.concurrent.atomic.AtomicLong;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpRequest;
import org.springframework.http.HttpStatus;
import org.springframework.http.client.ClientHttpRequestExecution;
import org.springframework.http.client.ClientHttpRequestInterceptor;
import org.springframework.http.client.ClientHttpResponse;
import org.springframework.stereotype.Component;

/**
 * 응답 헤더로 로컬 리미터를 서버 상태에 맞춤. 헤더가 없거나 숫자가 아니면 정상 호출을 살리기 위해 무시.
 * {@code Authorization} 요청은 앱 예산이 아닌 사용자 토큰용 예산에서 차감되므로 보정·정지 모두 제외
 */
@Slf4j
@Component
public class SolvedAcRateLimitInterceptor implements ClientHttpRequestInterceptor {

    static final String LIMIT_HEADER = "X-RateLimit-Limit";
    static final String REMAINING_HEADER = "X-RateLimit-Remaining";

    private static final long UNSEEN = -1;

    private final SolvedAcRateLimiter rateLimiter;
    private final long configuredCapacity;
    private final AtomicLong lastSeenLimit = new AtomicLong(UNSEEN);

    public SolvedAcRateLimitInterceptor(SolvedAcRateLimiter rateLimiter, SolvedAcProperties properties) {
        this.rateLimiter = rateLimiter;
        this.configuredCapacity = properties.rateLimit().capacity();
    }

    @Override
    public ClientHttpResponse intercept(HttpRequest request, byte[] body, ClientHttpRequestExecution execution)
            throws IOException {
        ClientHttpResponse response = execution.execute(request, body);
        if (request.getHeaders().getFirst(HttpHeaders.AUTHORIZATION) != null) {
            return response;
        }

        HttpHeaders headers = response.getHeaders();
        reportLimit(headers.getFirst(LIMIT_HEADER));

        Long remaining = parseLong(headers.getFirst(REMAINING_HEADER));
        if (remaining != null) {
            rateLimiter.correctRemaining(remaining);
            // 로컬 잔량 조회도 잠금을 잡으므로 DEBUG 일 때만 호출
            if (log.isDebugEnabled()) {
                log.debug(
                        "solved.ac 잔량: remaining={} local={} [{}] {}",
                        remaining,
                        rateLimiter.availableTokens(),
                        request.getMethod(),
                        request.getURI().getPath());
            }
        }

        if (response.getStatusCode().value() == HttpStatus.TOO_MANY_REQUESTS.value()) {
            Duration retryAfter = SolvedAcRetryAfter.parse(headers.getFirst(SolvedAcRetryAfter.HEADER), Instant.now());
            rateLimiter.pause(retryAfter);
        }
        return response;
    }

    private void reportLimit(String header) {
        Long limit = parseLong(header);
        if (limit == null || lastSeenLimit.getAndSet(limit) == limit) {
            return;
        }
        if (limit == configuredCapacity) {
            log.info("solved.ac X-RateLimit-Limit={} (설정 capacity 와 같음)", limit);
        } else {
            log.warn(
                    "solved.ac X-RateLimit-Limit={} 가 설정 capacity={} 와 다르다 — 클라이언트 배수를 확인하고 solvedac.rate-limit 을 맞출 것",
                    limit,
                    configuredCapacity);
        }
    }

    private static Long parseLong(String value) {
        if (value == null) {
            return null;
        }
        try {
            return Long.parseLong(value.trim());
        } catch (NumberFormatException e) {
            return null;
        }
    }
}
