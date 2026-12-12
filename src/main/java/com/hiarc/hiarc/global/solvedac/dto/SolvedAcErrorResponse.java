package com.hiarc.hiarc.global.solvedac.dto;

/**
 * solved.ac 오류 봉투 {@code {"error": {"code", "message", "details"}}}. {@code details} 는 쓰지 않는다.
 *
 * <p>OAuth 엔드포인트만 RFC 6749 형식({@code {"error": "invalid_client", ...}})을 쓰는데, 이 클라이언트는 OAuth 엔드포인트를 부르지
 * 않는다. 그 형식이 오면 {@code error} 가 객체가 아니라 파싱이 실패하고, 호출부는 봉투가 아닌 응답으로 다룬다.
 */
public record SolvedAcErrorResponse(ErrorBody error) {

    public record ErrorBody(String code, String message) {}

    /** 로그용 한 줄 요약. 오류 코드와 메시지는 solved.ac 가 만든 문장이라 개인정보가 없다. */
    public String describe() {
        return error.code() + ": " + error.message();
    }
}
