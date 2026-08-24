package com.hiarc.hiarc.global.linearsolve.dto;

import java.util.Map;

/**
 * 파트너 API 공통 오류 형식. 명세서 §3 — {@code {"error": {"code": "…", "message": "…", "detail": {…}}}}.
 *
 * <p>명세서 §02 가 정의한 {@code code} 값: {@code invalid_token}(401), {@code insufficient_scope}(403), {@code
 * not_found}(404), {@code invalid_range}(422), {@code rate_limited}(429).
 *
 * <p>v0.5.2 가 §3.4 · §3.6 에서 값을 더 늘렸다: {@code invalid_request}(422), 그리고 409 계열 {@code
 * group_title_conflict} · {@code not_partner_managed} · {@code already_in_another_team} · {@code ambiguous_handle} ·
 * {@code seat_limit_exceeded} · {@code cannot_remove_owner}. <b>같은 상태 코드에 서로 다른 {@code code} 가 온다</b>는
 * 뜻이므로 매핑은 상태 코드가 아니라 이 값을 먼저 본다({@code LinearSolveErrorHandler}).
 */
public record PartnerErrorResponse(ErrorBody error) {

    public record ErrorBody(String code, String message, Map<String, Object> detail) {}

    /** 오류 코드. {@code error} 가 없거나 코드가 비면 {@code null} — 호출부가 상태 코드로 폴백한다. */
    public String errorCode() {
        return error == null ? null : error.code();
    }

    /** 로그에 남길 짧은 요약. 바디가 비어 있거나 형식이 달라도 NPE 없이 문자열을 돌려준다. */
    public String describe() {
        if (error == null) {
            return "(no error body)";
        }
        return "%s: %s".formatted(error.code(), error.message());
    }
}
