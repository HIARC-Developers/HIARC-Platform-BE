package com.hiarc.hiarc.global.security.oauth2;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.boot.context.properties.bind.Binder;
import org.springframework.boot.context.properties.bind.PropertySourcesPlaceholdersResolver;
import org.springframework.boot.context.properties.source.ConfigurationPropertySources;
import org.springframework.boot.env.YamlPropertySourceLoader;
import org.springframework.boot.security.oauth2.client.autoconfigure.OAuth2ClientProperties;
import org.springframework.boot.security.oauth2.client.autoconfigure.OAuth2ClientPropertiesMapper;
import org.springframework.core.env.PropertySource;
import org.springframework.core.io.ClassPathResource;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.security.oauth2.client.registration.ClientRegistration;
import org.springframework.security.oauth2.client.registration.InMemoryClientRegistrationRepository;
import org.springframework.security.oauth2.core.AuthorizationGrantType;
import org.springframework.security.oauth2.core.ClientAuthenticationMethod;
import org.springframework.security.oauth2.core.endpoint.OAuth2AuthorizationRequest;

/**
 * 운영 설정 파일 {@code application-security.yml} 의 solved.ac 등록 검증.
 *
 * <p>테스트 컨텍스트는 test 리소스의 더미 등록을 쓰므로 운영 yml 의 오타를 잡지 못한다. 여기서는 운영 yml 을 직접 읽어 Spring Boot 와 같은 방식으로
 * {@link ClientRegistration} 을 만들고, 그 등록으로 인가 요청을 만들었을 때 PKCE(S256)가 붙는지까지 본다. 네트워크는 쓰지 않는다.
 */
class SolvedAcRegistrationConfigTest {

    private static ClientRegistration solvedAcRegistration() throws Exception {
        List<PropertySource<?>> loaded = new YamlPropertySourceLoader()
                .load("application-security", new ClassPathResource("application-security.yml"));
        Binder binder =
                new Binder(ConfigurationPropertySources.from(loaded), new PropertySourcesPlaceholdersResolver(loaded));
        OAuth2ClientProperties properties = binder.bind("spring.security.oauth2.client", OAuth2ClientProperties.class)
                .get();
        Map<String, ClientRegistration> registrations =
                new OAuth2ClientPropertiesMapper(properties).asClientRegistrations();
        assertThat(registrations).containsOnlyKeys("solvedac");
        return registrations.get("solvedac");
    }

    @Test
    @DisplayName("solved.ac 등록은 OIDC 가 아닌 인가 코드 방식이고, 엔드포인트와 콜백 경로가 정해진 값이다")
    void registrationShape() throws Exception {
        ClientRegistration registration = solvedAcRegistration();

        assertThat(registration.getAuthorizationGrantType()).isEqualTo(AuthorizationGrantType.AUTHORIZATION_CODE);
        assertThat(registration.getClientAuthenticationMethod())
                .isEqualTo(ClientAuthenticationMethod.CLIENT_SECRET_BASIC);
        assertThat(registration.getScopes()).as("openid 를 요청하면 OIDC 경로로 빠진다").containsExactly("profile");
        assertThat(registration.getRedirectUri()).isEqualTo("{baseUrl}/login/oauth2/code/{registrationId}");
        assertThat(registration.getProviderDetails().getAuthorizationUri())
                .isEqualTo("https://solved.ac/oauth/authorize");
        assertThat(registration.getProviderDetails().getTokenUri()).isEqualTo("https://solved.ac/api/v4/oauth/token");
        assertThat(registration.getProviderDetails().getUserInfoEndpoint().getUserNameAttributeName())
                .isEqualTo("id");
    }

    @Test
    @DisplayName("운영 등록으로 만든 인가 요청에 PKCE(S256)가 붙고, redirect_uri 는 solvedac 콜백이다")
    void authorizationRequestCarriesPkce() throws Exception {
        CustomOAuth2AuthorizationRequestResolver resolver = new CustomOAuth2AuthorizationRequestResolver(
                new InMemoryClientRegistrationRepository(solvedAcRegistration()));
        MockHttpServletRequest request = new MockHttpServletRequest("GET", "/oauth2/authorization/solvedac");
        request.setServletPath("/oauth2/authorization/solvedac");
        request.setScheme("https");
        request.setServerName("api.hiarc.test");
        request.setServerPort(443);

        OAuth2AuthorizationRequest resolved = resolver.resolve(request);

        assertThat(resolved).isNotNull();
        assertThat(resolved.getAuthorizationRequestUri())
                .startsWith("https://solved.ac/oauth/authorize?")
                .contains("code_challenge_method=S256")
                .contains("code_challenge=");
        assertThat(resolved.getRedirectUri()).isEqualTo("https://api.hiarc.test/login/oauth2/code/solvedac");
    }
}
