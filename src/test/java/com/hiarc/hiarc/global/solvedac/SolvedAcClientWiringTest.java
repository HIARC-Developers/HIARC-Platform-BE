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
 * solved.ac 클라이언트 배선 검증.
 *
 * <p>단위 테스트는 프록시를 손으로 조립하므로 그룹명이나 프로퍼티 바인딩이 어긋나도 통과한다. 그 구멍을 이 테스트가 막는다. 테스트 리소스는 자격 증명을
 * 일부러 비워 두므로, 이 테스트가 돈다는 것 자체가 "자격 증명이 비어도 컨텍스트가 뜬다" 의 확인이다.
 *
 * <p>실제 호출은 하지 않는다. base-url 은 도달 불가 호스트로 고정되어 있다.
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
