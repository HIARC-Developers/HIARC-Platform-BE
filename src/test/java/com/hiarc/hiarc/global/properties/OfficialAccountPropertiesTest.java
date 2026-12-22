package com.hiarc.hiarc.global.properties;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.Map;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.boot.context.properties.bind.Binder;
import org.springframework.boot.context.properties.source.MapConfigurationPropertySource;

/**
 * 값이 비었을 때의 바인딩만 검증. yml 키 {@code solvedac-user-id} 와 {@code solvedAcUserId} 의 연결은
 * {@code SemesterEventHandlerTest} 의 공식 계정 강등 제외 단언이 대신 검증
 */
class OfficialAccountPropertiesTest {

    private static OfficialAccountProperties bind(Map<String, String> source) {
        return new Binder(new MapConfigurationPropertySource(source))
                .bindOrCreate("hiarc.official-account", OfficialAccountProperties.class);
    }

    @Test
    @DisplayName("값이 비어 있으면 null 이다 — 공식 계정이 없는 것으로 본다")
    void blankBindsToNull() {
        assertThat(bind(Map.of("hiarc.official-account.solvedac-user-id", "")).solvedAcUserId())
                .isNull();
        assertThat(bind(Map.of()).solvedAcUserId()).isNull();
    }
}
