package com.hiarc.hiarc.global.logging;

import java.util.List;

/**
 * 요청 로깅에서 제외할 경로 규칙.
 *
 * <p>정확 일치 목록이 아니라 <b>접두사 매칭</b>이다. Swagger 정적 자산처럼 하위 경로가 계속 늘어나는 대상은
 * 목록으로 관리하면 새 파일이 추가될 때마다 조용히 새기 때문이다.
 *
 * <p>여기 걸린 경로는 헬스체크 폴링·API 문서 조회라 트래픽 기록으로서의 가치가 없고, 분당 수십 건씩 들어와
 * CloudWatch 비용만 밀어 올린다.
 */
public final class LoggingPaths {

    /** 요청 로깅 대상에서 제외할 URI 접두사. */
    public static final List<String> EXCLUDED_PREFIXES = List.of(
            "/actuator", // 헬스체크 폴링
            "/swagger-ui", // Swagger UI 정적 자산
            "/v3/api-docs", // OpenAPI 문서
            "/favicon.ico");

    private LoggingPaths() {}

    /** URI 가 제외 접두사 중 하나로 시작하면 {@code true}. */
    public static boolean isExcluded(String uri) {
        if (uri == null) {
            return false;
        }
        return EXCLUDED_PREFIXES.stream().anyMatch(uri::startsWith);
    }
}
