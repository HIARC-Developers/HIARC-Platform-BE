package com.hiarc.hiarc.global.properties;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.Map;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.boot.context.properties.bind.Binder;
import org.springframework.boot.context.properties.source.MapConfigurationPropertySource;

/**
 * {@link OfficialAccountProperties} 바인딩 테스트.
 *
 * <p>yml 키는 {@code solvedac-user-id} 이고 레코드 컴포넌트는 {@code solvedAcUserId} 다. 완화 바인딩이 둘을 같은 키로 보는지, 환경변수가 비면
 * 기동을 막지 않고 {@code null} 이 되는지를 고정한다.
 */
class OfficialAccountPropertiesTest {

    private static OfficialAccountProperties bind(Map<String, String> source) {
        return new Binder(new MapConfigurationPropertySource(source))
                .bindOrCreate("hiarc.official-account", OfficialAccountProperties.class);
    }

    @Test
    @DisplayName("solvedac-user-id 키가 solvedAcUserId 에 묶인다")
    void bindsDashedKey() {
        assertThat(bind(Map.of("hiarc.official-account.solvedac-user-id", "777777"))
                        .solvedAcUserId())
                .isEqualTo(777_777L);
    }

    @Test
    @DisplayName("값이 비어 있으면 null 이다 — 공식 계정이 없는 것으로 본다")
    void blankBindsToNull() {
        assertThat(bind(Map.of("hiarc.official-account.solvedac-user-id", "")).solvedAcUserId())
                .isNull();
        assertThat(bind(Map.of()).solvedAcUserId()).isNull();
    }
}
