package com.hiarc.hiarc.global.properties;

import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * solved.ac API v4 클라이언트 설정.
 *
 * <p>클라이언트 ID·시크릿은 모든 요청의 {@code x-client-id}·{@code x-client-secret} 헤더로 나간다. 비어 있어도 컨텍스트는 떠야 하므로
 * 여기서 검증하지 않는다 — 실제 호출이 {@code 401 invalid_client} 로 실패하면서 드러난다.
 *
 * <p>base URL·타임아웃은 여기가 아니라 {@code spring.http.serviceclient.solvedac.*} 가 담당한다(Boot 의 HTTP Service
 * Client 프로퍼티).
 *
 * @param clientId solved.ac 콘솔에서 발급한 클라이언트 ID. 개발·운영이 따로 발급받는다
 * @param clientSecret 위 클라이언트의 시크릿
 * @param rateLimit 로컬 토큰 버킷 설정 ({@code SolvedAcRateLimiter})
 */
@ConfigurationProperties(prefix = "solvedac")
public record SolvedAcProperties(String clientId, String clientSecret, RateLimit rateLimit) {

    public SolvedAcProperties {
        clientId = clientId == null ? "" : clientId.trim();
        clientSecret = clientSecret == null ? "" : clientSecret.trim();
        if (rateLimit == null) {
            throw new IllegalArgumentException("solvedac.rate-limit 설정이 없다");
        }
    }

    /** 두 값이 모두 있어야 solved.ac 가 앱을 식별한다. */
    public boolean hasCredentials() {
        return !clientId.isEmpty() && !clientSecret.isEmpty();
    }

    /**
     * solved.ac 앱 공용 예산(사용자 토큰 없는 요청)을 흉내 내는 로컬 토큰 버킷 설정.
     *
     * <p>solved.ac 의 예산은 클라이언트 배수에 비례한다. 배수가 바뀌면 {@code capacity} 와 {@code refillPerSecond} 를 함께 곱한다.
     *
     * @param capacity 버킷 크기(유닛). 요청 하나가 1유닛이다
     * @param refillPerSecond 초당 충전량
     * @param reserve 배치가 손대지 않고 남겨 두는 몫. 로그인처럼 사람이 기다리는 호출용이다
     * @param batchPerSecond 배치 호출의 최대 속도. {@code 1 / batchPerSecond} 초마다 슬롯이 하나 열린다
     */
    public record RateLimit(int capacity, double refillPerSecond, int reserve, double batchPerSecond) {

        public RateLimit {
            if (capacity <= 0) {
                throw new IllegalArgumentException("solvedac.rate-limit.capacity 는 0보다 커야 한다: " + capacity);
            }
            if (!(refillPerSecond > 0)) {
                throw new IllegalArgumentException(
                        "solvedac.rate-limit.refill-per-second 는 0보다 커야 한다: " + refillPerSecond);
            }
            // 배치가 한 번이라도 통과하려면 reserve 위에 1유닛 이상의 자리가 있어야 한다.
            if (reserve < 0 || reserve >= capacity) {
                throw new IllegalArgumentException("solvedac.rate-limit.reserve 는 0 이상 capacity 미만이어야 한다: " + reserve);
            }
            if (!(batchPerSecond > 0)) {
                throw new IllegalArgumentException(
                        "solvedac.rate-limit.batch-per-second 는 0보다 커야 한다: " + batchPerSecond);
            }
        }
    }
}
