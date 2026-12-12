package com.hiarc.hiarc.global.config;

import com.hiarc.hiarc.global.properties.SolvedAcProperties;
import com.hiarc.hiarc.global.solvedac.api.SolvedAcUserApi;
import com.hiarc.hiarc.global.solvedac.support.SolvedAcErrorHandler;
import com.hiarc.hiarc.global.solvedac.support.SolvedAcRateLimitInterceptor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpStatusCode;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.support.RestClientHttpServiceGroupConfigurer;
import org.springframework.web.service.registry.ImportHttpServices;

/**
 * solved.ac API v4 클라이언트 배선.
 *
 * <p>{@code global/solvedac/api} 의 {@code @HttpExchange} 인터페이스를 {@code solvedac} 그룹으로 등록하고, 그 그룹의 {@code
 * RestClient} 에 클라이언트 헤더 두 개·리미터 보정 인터셉터·오류 변환을 붙인다. base URL 과 타임아웃은 {@code
 * spring.http.serviceclient.solvedac.*} 가 담당한다.
 *
 * <p>LinearSolve 클라이언트와 달리 OAuth2 인터셉터도 snake_case 컨버터도 없다. 앱 인증은 모든 요청의 {@code x-client-id}·{@code
 * x-client-secret} 헤더로 하고, solved.ac 응답은 camelCase 라 Boot 기본 컨버터를 그대로 쓴다. 사용자 토큰이 필요한 호출은 메서드 인자로
 * {@code Authorization} 을 받는다.
 *
 * <p>자격 증명이 비어 있어도 컨텍스트는 뜬다. 헤더를 붙이지 않고 기동 시 경고만 남기며, 실제 호출이 {@code 401} 로 실패하면서 드러난다.
 */
@Slf4j
@Configuration
@ImportHttpServices(group = SolvedAcClientConfig.GROUP_NAME, basePackageClasses = SolvedAcUserApi.class)
public class SolvedAcClientConfig {

    /** {@code @ImportHttpServices} 그룹명이자 {@code spring.http.serviceclient} 아래 키. */
    public static final String GROUP_NAME = "solvedac";

    static final String CLIENT_ID_HEADER = "x-client-id";
    static final String CLIENT_SECRET_HEADER = "x-client-secret";

    @Bean
    RestClientHttpServiceGroupConfigurer solvedAcGroupConfigurer(
            SolvedAcProperties properties,
            SolvedAcRateLimitInterceptor rateLimitInterceptor,
            SolvedAcErrorHandler errorHandler) {
        if (!properties.hasCredentials()) {
            log.warn(
                    "solved.ac 클라이언트 자격 증명(SOLVEDAC_CLIENT_ID·SOLVEDAC_CLIENT_SECRET)이 비어 있다 — solved.ac 호출은 401 로 실패한다");
        }
        return groups -> groups.filterByName(GROUP_NAME)
                .forEachClient((group, builder) -> configure(builder, properties, rateLimitInterceptor, errorHandler));
    }

    /**
     * 그룹의 {@code RestClient.Builder} 에 붙이는 설정. 클라이언트 테스트가 같은 설정을 {@code MockRestServiceServer} 에 물린 빌더에 적용할 수
     * 있도록 따로 뺐다.
     */
    public static RestClient.Builder configure(
            RestClient.Builder builder,
            SolvedAcProperties properties,
            SolvedAcRateLimitInterceptor rateLimitInterceptor,
            SolvedAcErrorHandler errorHandler) {
        return builder.defaultHeaders(headers -> {
                    if (properties.hasCredentials()) {
                        headers.set(CLIENT_ID_HEADER, properties.clientId());
                        headers.set(CLIENT_SECRET_HEADER, properties.clientSecret());
                    }
                })
                .requestInterceptor(rateLimitInterceptor)
                .defaultStatusHandler(HttpStatusCode::isError, errorHandler);
    }
}
