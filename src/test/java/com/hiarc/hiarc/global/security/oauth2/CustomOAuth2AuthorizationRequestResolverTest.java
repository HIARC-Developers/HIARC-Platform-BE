package com.hiarc.hiarc.global.security.oauth2;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.security.oauth2.client.registration.ClientRegistration;
import org.springframework.security.oauth2.client.registration.InMemoryClientRegistrationRepository;
import org.springframework.security.oauth2.core.AuthorizationGrantType;
import org.springframework.security.oauth2.core.ClientAuthenticationMethod;
import org.springframework.security.oauth2.core.endpoint.OAuth2AuthorizationRequest;

/**
 * {@link CustomOAuth2AuthorizationRequestResolver} 단위 테스트.
 *
 * <p>LinearSolve 는 PKCE(S256) 미전송 시 인가를 거부하고 redirect_uri 를 문자 단위로 완전 일치 비교한다. 두 계약을 여기서 고정한다. 실제 OP 는
 * 호출하지 않는다 — 등록 정보만 인메모리로 만든다.
 */
class CustomOAuth2AuthorizationRequestResolverTest {

    private static final String REDIRECT_URI = "https://api.hiarc.test/login/oauth2/code/linearsolve";

    private final CustomOAuth2AuthorizationRequestResolver resolver =
            new CustomOAuth2AuthorizationRequestResolver(new InMemoryClientRegistrationRepository(registration()));

    /** confidential client(client_secret 보유) — 이 경우 Spring 은 PKCE 를 자동 적용하지 않는다. */
    private static ClientRegistration registration() {
        return ClientRegistration.withRegistrationId("linearsolve")
                .clientId("test-client-id")
                .clientSecret("test-client-secret")
                .clientAuthenticationMethod(ClientAuthenticationMethod.CLIENT_SECRET_BASIC)
                .authorizationGrantType(AuthorizationGrantType.AUTHORIZATION_CODE)
                .redirectUri(REDIRECT_URI)
                .scope("openid", "profile")
                .authorizationUri("https://op.example.com/api/o/authorize")
                .tokenUri("https://op.example.com/api/o/token")
                .jwkSetUri("https://op.example.com/api/o/jwks")
                .issuerUri("https://op.example.com/api/o")
                .userNameAttributeName("sub")
                .build();
    }

    private MockHttpServletRequest authorizationRequest(String queryString) {
        MockHttpServletRequest request = new MockHttpServletRequest("GET", "/oauth2/authorization/linearsolve");
        request.setServletPath("/oauth2/authorization/linearsolve");
        if (queryString != null) {
            request.setQueryString(queryString);
            String[] pair = queryString.split("=", 2);
            request.setParameter(pair[0], pair[1]);
        }
        return request;
    }

    @Test
    @DisplayName("confidential client 여도 PKCE(S256) 파라미터를 붙인다")
    void appliesPkceWithS256() {
        OAuth2AuthorizationRequest resolved = resolver.resolve(authorizationRequest(null));

        assertThat(resolved).isNotNull();
        assertThat(resolved.getAdditionalParameters()).containsEntry("code_challenge_method", "S256");
        assertThat(resolved.getAdditionalParameters().get("code_challenge")).isNotNull();
        assertThat(resolved.getAttributes().get("code_verifier")).isNotNull();
        assertThat(resolved.getAuthorizationRequestUri()).contains("code_challenge_method=S256");
    }

    @Test
    @DisplayName("target_url 이 있어도 redirect_uri 를 가공하지 않는다")
    void keepsRedirectUriByteForByte() {
        OAuth2AuthorizationRequest resolved =
                resolver.resolve(authorizationRequest("target_url=https://hiarc-official.com"));

        assertThat(resolved).isNotNull();
        assertThat(resolved.getRedirectUri()).isEqualTo(REDIRECT_URI);
        assertThat(resolved.getAuthorizationRequestUri()).doesNotContain("target_url");
    }

    @Test
    @DisplayName("registrationId 를 지정한 resolve 도 동일하게 동작한다")
    void resolveByRegistrationId() {
        OAuth2AuthorizationRequest resolved =
                resolver.resolve(new MockHttpServletRequest("GET", "/anything"), "linearsolve");

        assertThat(resolved).isNotNull();
        assertThat(resolved.getRedirectUri()).isEqualTo(REDIRECT_URI);
        assertThat(resolved.getAdditionalParameters()).containsEntry("code_challenge_method", "S256");
    }

    @Test
    @DisplayName("인가 엔드포인트 경로가 아니면 null 을 반환한다")
    void nonAuthorizationPathReturnsNull() {
        assertThat(resolver.resolve(new MockHttpServletRequest("GET", "/auth/me")))
                .isNull();
    }
}
