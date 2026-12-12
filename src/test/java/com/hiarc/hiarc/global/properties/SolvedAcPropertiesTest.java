package com.hiarc.hiarc.global.properties;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

/** {@link SolvedAcProperties} 단위 테스트. 잘못된 버킷 설정은 기동 시점에 막는다. */
class SolvedAcPropertiesTest {

    private static final SolvedAcProperties.RateLimit DEFAULTS = new SolvedAcProperties.RateLimit(600, 2, 120, 1.6);

    @Test
    @DisplayName("자격 증명은 null 이면 빈 문자열이 되고, 둘 다 있어야 hasCredentials 다")
    void credentials() {
        assertThat(new SolvedAcProperties(null, null, DEFAULTS).hasCredentials())
                .isFalse();
        assertThat(new SolvedAcProperties("id", " ", DEFAULTS).hasCredentials()).isFalse();
        assertThat(new SolvedAcProperties(" id ", "secret", DEFAULTS)).satisfies(p -> {
            assertThat(p.hasCredentials()).isTrue();
            assertThat(p.clientId()).isEqualTo("id");
        });
    }

    @Test
    @DisplayName("rate-limit 설정이 없으면 기동하지 않는다")
    void requiresRateLimit() {
        assertThatThrownBy(() -> new SolvedAcProperties("id", "secret", null))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @ParameterizedTest(name = "capacity={0} refill={1} reserve={2} batch={3}")
    @DisplayName("버킷이 성립하지 않는 값은 거절한다")
    @CsvSource({"0,   2, 0,   1.6", "600, 0, 120, 1.6", "600, 2, -1,  1.6", "600, 2, 600, 1.6", "600, 2, 120, 0"})
    void rejectsInvalidRateLimit(int capacity, double refill, int reserve, double batch) {
        assertThatThrownBy(() -> new SolvedAcProperties.RateLimit(capacity, refill, reserve, batch))
                .isInstanceOf(IllegalArgumentException.class);
    }
}
