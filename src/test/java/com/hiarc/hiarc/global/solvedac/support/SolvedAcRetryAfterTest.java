package com.hiarc.hiarc.global.solvedac.support;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Duration;
import java.time.Instant;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.NullAndEmptySource;
import org.junit.jupiter.params.provider.ValueSource;

/** {@link SolvedAcRetryAfter} 단위 테스트. 기준 시각은 고정값이라 실행 날짜와 무관하다. */
class SolvedAcRetryAfterTest {

    private static final Instant NOW = Instant.parse("2026-03-02T09:00:00Z");

    @ParameterizedTest(name = "\"{0}\" → {1}ms")
    @DisplayName("초 단위 값은 밀리초 올림으로 읽는다")
    @CsvSource({"0, 0", "7, 7000", "' 12 ', 12000", "1.5, 1500", "0.0001, 1"})
    void parsesSeconds(String header, long expectedMillis) {
        assertThat(SolvedAcRetryAfter.parse(header, NOW)).isEqualTo(Duration.ofMillis(expectedMillis));
    }

    @Test
    @DisplayName("HTTP 날짜는 기준 시각까지 남은 시간으로 읽는다")
    void parsesHttpDate() {
        assertThat(SolvedAcRetryAfter.parse("Mon, 2 Mar 2026 09:00:30 GMT", NOW))
                .isEqualTo(Duration.ofSeconds(30));
    }

    @Test
    @DisplayName("이미 지난 HTTP 날짜는 0 이다")
    void pastHttpDateIsZero() {
        assertThat(SolvedAcRetryAfter.parse("Mon, 2 Mar 2026 08:59:00 GMT", NOW))
                .isEqualTo(Duration.ZERO);
    }

    @ParameterizedTest(name = "\"{0}\"")
    @DisplayName("1시간을 넘는 값은 1시간으로 줄인다")
    @ValueSource(strings = {"3600.001", "9999999999", "1e50000000", "Fri, 31 Dec 9999 23:59:59 GMT"})
    void capsAtMax(String header) {
        assertThat(SolvedAcRetryAfter.parse(header, NOW)).isEqualTo(SolvedAcRetryAfter.MAX);
    }

    @Test
    @DisplayName("1밀리초보다 작은 양수는 지수가 커도 1밀리초로 읽는다")
    void tinyPositiveIsOneMillisecond() {
        assertThat(SolvedAcRetryAfter.parse("1e-50000000", NOW)).isEqualTo(Duration.ofMillis(1));
    }

    @ParameterizedTest(name = "\"{0}\"")
    @DisplayName("없거나 읽을 수 없는 값은 기본값(1초)을 쓴다")
    @NullAndEmptySource
    @ValueSource(strings = {"  ", "soon", "-3", "NaN", "Infinity"})
    void fallsBack(String header) {
        assertThat(SolvedAcRetryAfter.parse(header, NOW)).isEqualTo(SolvedAcRetryAfter.FALLBACK);
    }
}
