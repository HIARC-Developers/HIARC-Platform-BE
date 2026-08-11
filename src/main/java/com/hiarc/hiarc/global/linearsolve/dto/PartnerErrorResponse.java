package com.hiarc.hiarc.global.linearsolve.dto;

import java.util.Map;

/**
 * 파트너 API 공통 오류 형식. 명세서 §3 — {@code {"error": {"code": "…", "message": "…", "detail": {…}}}}.
 *
 * <p>명세서가 정의한 {@code code} 값: {@code invalid_token}(401), {@code insufficient_scope}(403), {@code
 * not_found}(404), {@code invalid_range}(422), {@code rate_limited}(429).
 */
public record PartnerErrorResponse(ErrorBody error) {

    public record ErrorBody(String code, String message, Map<String, Object> detail) {}

    /** 로그에 남길 짧은 요약. 바디가 비어 있거나 형식이 달라도 NPE 없이 문자열을 돌려준다. */
    public String describe() {
        if (error == null) {
            return "(no error body)";
        }
        return "%s: %s".formatted(error.code(), error.message());
    }
}
