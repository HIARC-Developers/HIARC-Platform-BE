package com.hiarc.hiarc.global.logging;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.util.Locale;
import lombok.extern.slf4j.Slf4j;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

/**
 * 모든 HTTP 요청을 한 줄로 남기는 필터.
 *
 * <pre>
 * [REQUEST] GET /api/v1/studies/1 200 (0.123s) query=page=0&amp;size=10
 * </pre>
 *
 * <p><b>본문을 절대 읽지 않는다.</b> 이메일 인증 코드·JWT·가입 폼이 요청 본문으로 오간다. CloudWatch 에 평문으로
 * 한 번 남으면 회수할 수 없으므로 {@code ContentCachingRequestWrapper} 도 쓰지 않는다 — 버퍼링 비용도, 유출
 * 위험도 지지 않는다.
 *
 * <p>{@link Ordered#HIGHEST_PRECEDENCE} 로 등록해 Security 필터 체인(order -100)보다 앞에 선다. 그래야
 * 401/403 으로 막힌 요청도 한 줄이 남는다.
 *
 * <p>로깅 실패가 요청을 깨뜨리지 않는다 — 기록에 실패하면 삼키고 진행한다.
 */
@Slf4j
@Component
@Order(Ordered.HIGHEST_PRECEDENCE)
public class RequestLoggingFilter extends OncePerRequestFilter {

    /** 체인이 예외로 빠져나갔을 때 상태 코드 자리에 넣는 값. */
    static final String FAILED_STATUS = "ERR";

    private static final double NANOS_PER_SECOND = 1_000_000_000.0;

    @Override
    protected boolean shouldNotFilter(HttpServletRequest request) {
        return LoggingPaths.isExcluded(request.getRequestURI());
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain filterChain)
            throws ServletException, IOException {
        long startedAt = System.nanoTime();
        boolean completed = false;
        try {
            filterChain.doFilter(request, response);
            completed = true;
        } finally {
            logRequest(request, response, startedAt, completed);
        }
    }

    private void logRequest(
            HttpServletRequest request, HttpServletResponse response, long startedAt, boolean completed) {
        try {
            // 예외로 빠져나간 경우 response.getStatus() 는 아직 200 일 수 있어 그대로 찍으면 거짓말이 된다.
            String status = completed ? String.valueOf(response.getStatus()) : FAILED_STATUS;
            String elapsed = String.format(Locale.ROOT, "%.3f", (System.nanoTime() - startedAt) / NANOS_PER_SECOND);
            String query = request.getQueryString();

            if (query == null) {
                log.info("[REQUEST] {} {} {} ({}s)", request.getMethod(), request.getRequestURI(), status, elapsed);
            } else {
                log.info(
                        "[REQUEST] {} {} {} ({}s) query={}",
                        request.getMethod(),
                        request.getRequestURI(),
                        status,
                        elapsed,
                        query);
            }
        } catch (Exception e) {
            // 관측이 요청을 깨뜨려서는 안 된다. 이 한 줄을 잃는 대가로 요청은 그대로 진행시킨다.
        }
    }
}
