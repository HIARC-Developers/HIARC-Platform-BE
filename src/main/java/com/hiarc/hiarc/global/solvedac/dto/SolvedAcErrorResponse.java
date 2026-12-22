package com.hiarc.hiarc.global.solvedac.dto;

/**
 * solved.ac 오류 봉투 {@code {"error": {"code", "message", "details"}}}. {@code details} 는 쓰지 않음.
 * OAuth 엔드포인트 전용인 RFC 6749 형식이 오면 {@code error} 가 객체가 아니라 파싱에 실패하고, 봉투가 아닌 응답으로 처리
 */
public record SolvedAcErrorResponse(ErrorBody error) {

    public record ErrorBody(String code, String message) {}

    /** 로그용 한 줄 요약. 오류 코드와 메시지는 solved.ac 가 만든 문장이라 개인정보 없음 */
    public String describe() {
        return error.code() + ": " + error.message();
    }
}
