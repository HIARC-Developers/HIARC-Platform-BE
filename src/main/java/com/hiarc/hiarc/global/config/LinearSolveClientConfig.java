package com.hiarc.hiarc.global.config;

import com.hiarc.hiarc.global.linearsolve.api.LinearSolveUserApi;
import com.hiarc.hiarc.global.linearsolve.support.LinearSolveErrorHandler;
import com.hiarc.hiarc.global.linearsolve.support.LinearSolveJsonMappers;
import com.hiarc.hiarc.global.linearsolve.support.LinearSolveRateLimitLogger;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.Ordered;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.converter.json.JacksonJsonHttpMessageConverter;
import org.springframework.security.authentication.AnonymousAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.authority.AuthorityUtils;
import org.springframework.security.oauth2.client.AuthorizedClientServiceOAuth2AuthorizedClientManager;
import org.springframework.security.oauth2.client.InMemoryOAuth2AuthorizedClientService;
import org.springframework.security.oauth2.client.OAuth2AuthorizedClientManager;
import org.springframework.security.oauth2.client.OAuth2AuthorizedClientProviderBuilder;
import org.springframework.security.oauth2.client.OAuth2AuthorizedClientService;
import org.springframework.security.oauth2.client.registration.ClientRegistrationRepository;
import org.springframework.security.oauth2.client.web.client.OAuth2ClientHttpRequestInterceptor;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.support.RestClientHttpServiceGroupConfigurer;
import org.springframework.web.service.registry.ImportHttpServices;
import tools.jackson.databind.json.JsonMapper;

/**
 * LinearSolve 파트너 API 클라이언트 배선. 명세서 §2 · §3.
 *
 * <p>{@code global/linearsolve/api} 의 {@code @HttpExchange} 인터페이스를 {@code linearsolve-partner} 그룹으로
 * 등록하고, 그 그룹의 {@code RestClient} 에 토큰 인증·에러 변환·snake_case 매핑을 붙인다. base URL 과 타임아웃은
 * {@code spring.http.serviceclient.linearsolve-partner.*} 가 담당한다.
 *
 * <h2>왜 토큰을 직접 캐싱하지 않는가</h2>
 *
 * 파트너 토큰은 {@code client_credentials} 그랜트다 — 1시간 만료, refresh 토큰 없음(명세서 §2.1). Spring Security 의
 * {@code ClientCredentialsOAuth2AuthorizedClientProvider} 가 만료를 감지해(기본 60초 여유) 재발급하고, 토큰 엔드포인트를
 * OIDC 로그인과 같은 discovery 문서에서 읽는다 — {@code /api/o/token/} 을 하드코딩하지 않아도 된다.
 *
 * <h2>단, 기본값 그대로 쓰면 안 된다</h2>
 *
 * Spring Security 의 기본 모델은 <b>사용자 중심</b>이다. {@code OAuth2AuthorizedClient} 는 {@code
 * (registrationId, principalName)} 으로 저장되고, 서블릿 기본 매니저는 principal 을 {@code SecurityContextHolder}
 * 에서 꺼내 토큰을 HTTP 세션에 담는다. 이 클라이언트의 호출자는 스케줄러·{@code @Async} 라 요청도 인증도 없고, 요청 스레드에서 호출하면
 * <b>로그인한 회원 수만큼 토큰을 따로 발급</b>받아 레이트 리밋을 태운다. 그래서 두 가지를 명시적으로 바꾼다:
 *
 * <ul>
 *   <li>{@link AuthorizedClientServiceOAuth2AuthorizedClientManager} + 인메모리 저장 — 서블릿 요청 불필요
 *   <li>{@link #PARTNER_PRINCIPAL} 고정 — 프로세스 전체에 토큰 1개만 캐싱된다
 * </ul>
 *
 * <p>{@code client_secret} 로테이션(명세서 §2.2)은 코드가 아니라 <b>환경변수 교체 + 재배포</b>로 처리한다.
 */
@Configuration
@ImportHttpServices(group = LinearSolveClientConfig.GROUP_NAME, basePackageClasses = LinearSolveUserApi.class)
public class LinearSolveClientConfig {

    /** {@code @ImportHttpServices} 그룹명 · OAuth2 registrationId · 프로퍼티 키를 모두 이 이름으로 맞춘다. */
    public static final String GROUP_NAME = "linearsolve-partner";

    /**
     * 토큰을 애플리케이션 단위로 1개만 캐싱하기 위한 고정 principal.
     *
     * <p>로그인 사용자와 무관해야 한다 — 이 토큰은 우리 서버가 LinearSolve 를 호출하려고 쓰는 것이지 사용자에게 귀속되지 않는다.
     */
    private static final Authentication PARTNER_PRINCIPAL = new AnonymousAuthenticationToken(
            "hiarc-linearsolve-partner",
            "hiarc-linearsolve-partner",
            AuthorityUtils.createAuthorityList("ROLE_ANONYMOUS"));

    /**
     * 파트너 토큰 전용 매니저. 이름을 명시해 다른 {@code OAuth2AuthorizedClientManager} 와 섞이지 않게 한다.
     *
     * <p>저장소가 인메모리라 인스턴스마다 토큰이 따로 잡히지만, 배포가 EC2 단일 인스턴스이고 토큰 발급 비용이 1시간에 1회라 문제되지 않는다.
     */
    @Bean
    OAuth2AuthorizedClientService linearSolvePartnerAuthorizedClientService(
            ClientRegistrationRepository clientRegistrationRepository) {
        return new InMemoryOAuth2AuthorizedClientService(clientRegistrationRepository);
    }

    @Bean
    OAuth2AuthorizedClientManager linearSolvePartnerAuthorizedClientManager(
            ClientRegistrationRepository clientRegistrationRepository,
            @Qualifier("linearSolvePartnerAuthorizedClientService")
                    OAuth2AuthorizedClientService authorizedClientService) {
        AuthorizedClientServiceOAuth2AuthorizedClientManager manager =
                new AuthorizedClientServiceOAuth2AuthorizedClientManager(
                        clientRegistrationRepository, authorizedClientService);
        // refresh 토큰이 없으므로 clientCredentials 만 등록한다 — 만료 시 같은 방식으로 재발급된다.
        manager.setAuthorizedClientProvider(OAuth2AuthorizedClientProviderBuilder.builder()
                .clientCredentials()
                .build());
        return manager;
    }

    @Bean
    RestClientHttpServiceGroupConfigurer linearSolvePartnerGroupConfigurer(
            @Qualifier("linearSolvePartnerAuthorizedClientManager")
                    OAuth2AuthorizedClientManager authorizedClientManager,
            @Qualifier("linearSolvePartnerAuthorizedClientService")
                    OAuth2AuthorizedClientService authorizedClientService,
            JsonMapper jsonMapper,
            LinearSolveErrorHandler errorHandler,
            LinearSolveRateLimitLogger rateLimitLogger) {

        OAuth2ClientHttpRequestInterceptor oauth2Interceptor =
                new OAuth2ClientHttpRequestInterceptor(authorizedClientManager);
        oauth2Interceptor.setClientRegistrationIdResolver(request -> GROUP_NAME);
        oauth2Interceptor.setPrincipalResolver(request -> PARTNER_PRINCIPAL);
        // 401 을 받으면 캐시된 토큰을 버려 다음 호출에서 재발급되게 한다.
        oauth2Interceptor.setAuthorizationFailureHandler(
                OAuth2ClientHttpRequestInterceptor.authorizationFailureHandler(authorizedClientService));

        JacksonJsonHttpMessageConverter snakeCaseConverter =
                new JacksonJsonHttpMessageConverter(LinearSolveJsonMappers.snakeCase(jsonMapper));

        return new RestClientHttpServiceGroupConfigurer() {

            /**
             * Boot 의 {@code RestClientCustomizerHttpServiceGroupConfigurer} 가 붙인 camelCase 컨버터를
             * 덮어써야 하므로 가장 늦게 적용한다.
             */
            @Override
            public int getOrder() {
                return Ordered.LOWEST_PRECEDENCE;
            }

            @Override
            public void configureGroups(Groups<RestClient.Builder> groups) {
                groups.filterByName(GROUP_NAME).forEachClient((group, builder) -> builder.requestInterceptor(
                                oauth2Interceptor)
                        .requestInterceptor(rateLimitLogger)
                        .defaultStatusHandler(HttpStatusCode::isError, errorHandler)
                        .configureMessageConverters(converters -> converters.withJsonConverter(snakeCaseConverter)));
            }
        };
    }
}
