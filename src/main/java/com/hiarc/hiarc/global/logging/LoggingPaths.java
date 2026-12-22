package com.hiarc.hiarc.global.logging;

import java.util.List;

/**
 * 헬스체크 폴링·API 문서 조회는 기록 가치 없이 CloudWatch 비용만 늘리므로 요청 로깅에서 제외.
 * Swagger 정적 자산처럼 하위 경로가 계속 늘어나는 대상이 새지 않도록 정확 일치가 아닌 접두사로 매칭
 */
public final class LoggingPaths {

    public static final List<String> EXCLUDED_PREFIXES = List.of(
            "/actuator", // 헬스체크 폴링
            "/swagger-ui", // Swagger UI 정적 자산
            "/v3/api-docs", // OpenAPI 문서
            "/favicon.ico");

    private LoggingPaths() {}

    public static boolean isExcluded(String uri) {
        if (uri == null) {
            return false;
        }
        return EXCLUDED_PREFIXES.stream().anyMatch(uri::startsWith);
    }
}
