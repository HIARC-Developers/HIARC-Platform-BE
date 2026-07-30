package com.hiarc.hiarc.global.mail;

import static org.assertj.core.api.Assertions.assertThat;

import com.hiarc.hiarc.global.properties.EmailVerificationProperties;
import java.util.List;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/** {@link EmailVerificationMailFactory} 단위 테스트 — 코드와 만료 안내가 본문에 실리는지 고정한다. */
class EmailVerificationMailFactoryTest {

    private EmailVerificationMailFactory factoryWithTtl(long ttlSeconds) {
        return new EmailVerificationMailFactory(new EmailVerificationProperties(
                ttlSeconds, 60L, 5, 10, "no-reply@hiarc.test", List.of("mail.hongik.ac.kr")));
    }

    @Test
    @DisplayName("제목은 발신 주체를 알 수 있게 고정되어 있다")
    void subject() {
        assertThat(factoryWithTtl(300L).subject()).isEqualTo("[HI-ARC] 이메일 인증 코드");
    }

    @Test
    @DisplayName("본문에 인증 코드와 만료 시간(분)이 들어간다")
    void bodyContainsCodeAndExpiry() {
        String body = factoryWithTtl(300L).body("123456");

        assertThat(body).contains("123456").contains("5분 후 만료");
    }

    @Test
    @DisplayName("TTL 이 1분 미만이어도 최소 1분으로 안내한다 (0분 안내 방지)")
    void bodyFloorsExpiryToOneMinute() {
        assertThat(factoryWithTtl(30L).body("123456")).contains("1분 후 만료");
    }
}
