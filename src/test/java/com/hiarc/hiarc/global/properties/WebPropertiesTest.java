package com.hiarc.hiarc.global.properties;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/** {@link WebProperties} 단위 테스트. */
class WebPropertiesTest {

    @Test
    @DisplayName("공지 상세 URL 을 만든다")
    void buildsNoticeUrl() {
        WebProperties properties = new WebProperties("https://hiarc-official.com");

        assertThat(properties.noticeUrl(42L)).isEqualTo("https://hiarc-official.com/notices/42");
    }

    @Test
    @DisplayName("base-url 끝에 슬래시가 있어도 // 가 생기지 않는다")
    void normalizesTrailingSlash() {
        WebProperties properties = new WebProperties("https://hiarc-official.com/");

        assertThat(properties.noticeUrl(42L)).isEqualTo("https://hiarc-official.com/notices/42");
    }

    @Test
    @DisplayName("base-url 이 null 이어도 NPE 없이 상대 경로를 돌려준다")
    void nullBaseUrlIsSafe() {
        WebProperties properties = new WebProperties(null);

        assertThat(properties.noticeUrl(42L)).isEqualTo("/notices/42");
    }
}
