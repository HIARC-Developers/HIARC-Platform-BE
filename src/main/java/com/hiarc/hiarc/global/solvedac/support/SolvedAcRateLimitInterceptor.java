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
 * 응답 헤더로 로컬 리미터를 서버 상태에 맞춘다.
 *
 * <ul>
 *   <li>{@code X-RateLimit-Remaining} 이 로컬 잔량보다 작으면 내린다
 *   <li>{@code 429} 면 {@code Retry-After} 동안 리미터를 멈춘다. 예외 변환은 {@link SolvedAcErrorHandler} 가 따로 한다
 *   <li>{@code X-RateLimit-Limit} 이 처음 보이거나 바뀌면 한 번 기록한다. 설정한 {@code capacity} 와 다르면 WARN 이다 — 클라이언트 배수를
 *       실측하는 단서이고, 다르면 설정을 실측값에 맞춰야 한다
 * </ul>
 *
 * <p><b>{@code Authorization} 이 붙은 요청은 아무것도 하지 않고 넘긴다.</b> solved.ac 가 그 요청을 사용자별 예산과 사용자 토큰용 공용
 * 예산(앱 예산의 200배)에서 차감하므로, 그 응답의 잔량으로 앱 예산을 고치면 값이 틀어진다. 같은 이유로 그 요청의 {@code 429} 도 앱 예산을 멈추지
 * 않는다.
 *
 * <p>헤더가 없거나 숫자가 아니면 조용히 넘어간다. 헤더 때문에 정상 호출을 실패시킬 이유는 없다.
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
            // 로컬 잔량 조회도 잠금을 잡으므로 DEBUG 가 꺼져 있으면 부르지 않는다.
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
