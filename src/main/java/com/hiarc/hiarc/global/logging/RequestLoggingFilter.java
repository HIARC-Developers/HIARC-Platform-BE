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
 * 인증 코드·JWT·가입 폼이 로그에 남지 않도록 본문 읽기 금지({@code ContentCachingRequestWrapper} 포함).
 * 401/403 으로 막힌 요청도 남도록 Security 필터 체인(order -100)보다 앞에 등록
 */
@Slf4j
@Component
@Order(Ordered.HIGHEST_PRECEDENCE)
public class RequestLoggingFilter extends OncePerRequestFilter {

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
            // 예외로 빠져나간 요청의 response.getStatus() 는 아직 200 일 수 있어 ERR 로 기록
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
            // 로깅 실패가 요청을 깨뜨리지 않도록 무시
        }
    }
}
