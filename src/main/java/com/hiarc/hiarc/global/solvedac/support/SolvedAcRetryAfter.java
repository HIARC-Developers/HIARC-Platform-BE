package com.hiarc.hiarc.global.solvedac.support;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Duration;
import java.time.Instant;
import java.time.ZonedDateTime;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;

/** solved.ac 명세에 {@code Retry-After} 형식이 없어, RFC 9110 이 허용하는 초 단위 정수와 HTTP 날짜를 모두 처리 */
final class SolvedAcRetryAfter {

    static final String HEADER = "Retry-After";

    /** 헤더가 없거나 해석할 수 없을 때 쉬는 시간. 0 이면 곧바로 다시 한도에 걸림 */
    static final Duration FALLBACK = Duration.ofSeconds(1);

    /** 한 번에 쉬는 시간의 상한. 버킷은 5분이면 다 차므로 훨씬 긴 값은 잘못 온 값이고, 그대로 두면 나노초 변환이 넘침 */
    static final Duration MAX = Duration.ofHours(1);

    private static final BigDecimal MAX_SECONDS = BigDecimal.valueOf(MAX.toSeconds());
    private static final BigDecimal ONE_MILLISECOND = new BigDecimal("0.001");

    private SolvedAcRetryAfter() {}

    /** @param now HTTP 날짜 형식일 때 남은 시간을 셀 기준 시각 */
    static Duration parse(String value, Instant now) {
        if (value == null || value.isBlank()) {
            return FALLBACK;
        }
        String trimmed = value.trim();
        Duration seconds = parseSeconds(trimmed);
        if (seconds != null) {
            return seconds;
        }
        try {
            Instant at = ZonedDateTime.parse(trimmed, DateTimeFormatter.RFC_1123_DATE_TIME)
                    .toInstant();
            Duration remaining = Duration.between(now, at);
            if (remaining.isNegative()) {
                return Duration.ZERO;
            }
            return remaining.compareTo(MAX) > 0 ? MAX : remaining;
        } catch (DateTimeParseException e) {
            return FALLBACK;
        }
    }

    /**
     * 초 단위(소수 허용) 값을 밀리초로 올림. 숫자가 아니거나 음수면 {@code null}.
     * {@code 1e50000000} 같은 값은 소수점을 옮기는 순간 거대한 정수가 되므로 상한·하한부터 비교
     */
    private static Duration parseSeconds(String value) {
        try {
            BigDecimal seconds = new BigDecimal(value);
            if (seconds.signum() < 0) {
                return null;
            }
            if (seconds.compareTo(MAX_SECONDS) > 0) {
                return MAX;
            }
            if (seconds.signum() == 0) {
                return Duration.ZERO;
            }
            if (seconds.compareTo(ONE_MILLISECOND) < 0) {
                return Duration.ofMillis(1);
            }
            long millis =
                    seconds.movePointRight(3).setScale(0, RoundingMode.CEILING).longValueExact();
            return Duration.ofMillis(millis);
        } catch (NumberFormatException | ArithmeticException e) {
            return null;
        }
    }
}
