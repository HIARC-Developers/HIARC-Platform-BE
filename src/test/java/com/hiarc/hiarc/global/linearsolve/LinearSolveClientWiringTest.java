package com.hiarc.hiarc.global.linearsolve;

import static org.assertj.core.api.Assertions.assertThat;

import com.hiarc.hiarc.global.config.LinearSolveClientConfig;
import com.hiarc.hiarc.global.linearsolve.api.LinearSolveNoticeApi;
import com.hiarc.hiarc.global.linearsolve.api.LinearSolveScoreboardApi;
import com.hiarc.hiarc.global.linearsolve.api.LinearSolveStudyApi;
import com.hiarc.hiarc.global.linearsolve.api.LinearSolveTeamApi;
import com.hiarc.hiarc.global.linearsolve.api.LinearSolveUserApi;
import com.hiarc.hiarc.support.IntegrationTestSupport;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.oauth2.client.registration.ClientRegistration;
import org.springframework.security.oauth2.client.registration.ClientRegistrationRepository;
import org.springframework.security.oauth2.core.AuthorizationGrantType;
import org.springframework.security.oauth2.core.ClientAuthenticationMethod;
import org.springframework.web.service.registry.HttpServiceProxyRegistry;

/**
 * LinearSolve 파트너 클라이언트 배선 검증.
 *
 * <p>단위 테스트는 프록시를 손으로 조립하므로 <b>설정 오타를 잡지 못한다</b> — 그룹명이 어긋나거나 OAuth2 registration 이 빠져도 단위 테스트는 전부
 * 통과한다. 그 구멍을 이 테스트가 막는다.
 *
 * <p>실제 호출은 하지 않는다. base-url 은 테스트 리소스에서 도달 불가 호스트로 고정되어 있다.
 */
class LinearSolveClientWiringTest extends IntegrationTestSupport {

    @Autowired
    private HttpServiceProxyRegistry proxyRegistry;

    @Autowired
    private ClientRegistrationRepository clientRegistrationRepository;

    @Test
    @DisplayName("@HttpExchange 인터페이스 5종이 linearsolve-partner 그룹으로 등록된다")
    void registersAllApisInGroup() {
        assertThat(proxyRegistry.getGroupNames()).contains(LinearSolveClientConfig.GROUP_NAME);
        assertThat(proxyRegistry.getClientTypesInGroup(LinearSolveClientConfig.GROUP_NAME))
                .contains(
                        LinearSolveUserApi.class,
                        LinearSolveScoreboardApi.class,
                        LinearSolveStudyApi.class,
                        LinearSolveNoticeApi.class,
                        LinearSolveTeamApi.class);
        assertThat(proxyRegistry.getClient(LinearSolveClientConfig.GROUP_NAME, LinearSolveUserApi.class))
                .isNotNull();
    }

    @Test
    @DisplayName("파트너 registration 은 client_credentials 이고 OIDC 로그인 등록과 분리되어 있다")
    void registersPartnerClientCredentials() {
        ClientRegistration partner =
                clientRegistrationRepository.findByRegistrationId(LinearSolveClientConfig.GROUP_NAME);

        assertThat(partner).isNotNull();
        assertThat(partner.getAuthorizationGrantType()).isEqualTo(AuthorizationGrantType.CLIENT_CREDENTIALS);
        assertThat(partner.getClientAuthenticationMethod()).isEqualTo(ClientAuthenticationMethod.CLIENT_SECRET_POST);
        assertThat(partner.getScopes())
                .containsExactlyInAnyOrder(
                        "partner.users.read",
                        "partner.scoreboard.read",
                        "partner.studies.write",
                        "partner.members.write");

        // OIDC 로그인 등록은 그대로 살아 있어야 한다 — 파트너 등록 추가가 로그인을 건드리면 안 된다.
        ClientRegistration login = clientRegistrationRepository.findByRegistrationId("linearsolve");
        assertThat(login).isNotNull();
        assertThat(login.getAuthorizationGrantType()).isEqualTo(AuthorizationGrantType.AUTHORIZATION_CODE);
        assertThat(login.getClientId()).isNotEqualTo(partner.getClientId());
    }
}
