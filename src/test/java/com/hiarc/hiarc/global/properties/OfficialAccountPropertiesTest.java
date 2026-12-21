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
 * <p>환경변수가 비면 기동을 막지 않고 {@code null} 이 되는지를 고정한다. yml 키 {@code solvedac-user-id} 가 레코드 컴포넌트
 * {@code solvedAcUserId} 에 묶이는지는 테스트 컨텍스트가 같은 키로 이 빈을 묶고 {@code SemesterEventHandlerTest} 가 그 값으로
 * 공식 계정의 강등 제외를 단언하므로, 어긋나면 그쪽이 깨진다.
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
