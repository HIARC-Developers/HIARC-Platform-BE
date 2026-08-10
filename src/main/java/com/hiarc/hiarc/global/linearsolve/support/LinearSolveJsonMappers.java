package com.hiarc.hiarc.global.linearsolve.support;

import tools.jackson.databind.PropertyNamingStrategies;
import tools.jackson.databind.cfg.DateTimeFeature;
import tools.jackson.databind.json.JsonMapper;

/**
 * LinearSolve 파트너 API 의 JSON 표현 규칙. 명세서 §3 · §4.
 *
 * <p>요청·응답이 전부 snake_case 인데 앱 기본은 camelCase 다. DTO 마다 {@code @JsonProperty} 를 흩뿌리는 대신 이 한 곳에서 처리한다 —
 * 새 DTO 에서 애너테이션 하나를 빠뜨려 조용히 null 이 되는 사고를 막는다. 이름 규칙에서 벗어나는 필드가 생기면 그 필드에만 {@code @JsonProperty} 를 붙이면
 * 된다.
 *
 * <p>{@code LinearSolveClientConfig} 와 골든 페이로드 테스트가 같은 메서드를 쓴다 — 테스트가 실제 매핑을 검증하게 하려는 의도다.
 */
public final class LinearSolveJsonMappers {

    private LinearSolveJsonMappers() {}

    /**
     * 앱 전역 매퍼를 복제해 이 API 의 표현 규칙만 덧입힌다. 원본은 건드리지 않는다.
     *
     * <ul>
     *   <li>프로퍼티 네이밍 snake_case
     *   <li>시각은 ISO-8601 문자열 — 명세서 §3 이 {@code 2026-07-26T14:00:00+09:00} 형식을 요구한다. 앱 전역 설정에
     *       기대지 않고 여기서 못 박는다: 외부 API 의 와이어 포맷이 전역 토글 하나에 흔들리면 안 된다.
     * </ul>
     */
    public static JsonMapper snakeCase(JsonMapper base) {
        return base.rebuild()
                .propertyNamingStrategy(PropertyNamingStrategies.SNAKE_CASE)
                .disable(DateTimeFeature.WRITE_DATES_AS_TIMESTAMPS)
                .build();
    }
}
