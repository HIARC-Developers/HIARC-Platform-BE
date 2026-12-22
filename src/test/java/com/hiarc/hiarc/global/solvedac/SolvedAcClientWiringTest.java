package com.hiarc.hiarc.global.solvedac;

import static org.assertj.core.api.Assertions.assertThat;

import com.hiarc.hiarc.global.config.SolvedAcClientConfig;
import com.hiarc.hiarc.global.properties.SolvedAcProperties;
import com.hiarc.hiarc.global.solvedac.api.SolvedAcUserApi;
import com.hiarc.hiarc.global.solvedac.support.SolvedAcRateLimiter;
import com.hiarc.hiarc.support.IntegrationTestSupport;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.service.registry.HttpServiceProxyRegistry;

/**
 * 프록시를 손으로 조립하는 단위 테스트가 놓치는 그룹명·프로퍼티 바인딩 오류 검증.
 * 자격 증명은 일부러 비워 두어, 비어 있어도 컨텍스트가 뜨는지 함께 확인
 */
class SolvedAcClientWiringTest extends IntegrationTestSupport {

    @Autowired
    private HttpServiceProxyRegistry proxyRegistry;

    @Autowired
    private SolvedAcProperties properties;

    @Autowired
    private SolvedAcRateLimiter rateLimiter;

    @Test
    @DisplayName("사용자 API 인터페이스만 solvedac 그룹으로 등록된다")
    void registersUserApiInGroup() {
        assertThat(proxyRegistry.getGroupNames()).contains(SolvedAcClientConfig.GROUP_NAME);
        assertThat(proxyRegistry.getClientTypesInGroup(SolvedAcClientConfig.GROUP_NAME))
                .containsExactly(SolvedAcUserApi.class);
        assertThat(proxyRegistry.getClient(SolvedAcClientConfig.GROUP_NAME, SolvedAcUserApi.class))
                .isNotNull();
    }

    @Test
    @DisplayName("자격 증명이 비어 있어도 컨텍스트가 뜨고, 버킷 설정은 프로퍼티대로 바인딩된다")
    void bootsWithoutCredentials() {
        assertThat(properties.hasCredentials()).isFalse();
        assertThat(properties.rateLimit()).isEqualTo(new SolvedAcProperties.RateLimit(600, 2, 120, 1.6));
        assertThat(rateLimiter.availableTokens()).isEqualTo(600);
    }
}
