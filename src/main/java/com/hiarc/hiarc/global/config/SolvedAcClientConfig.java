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
 * 앱 인증은 헤더 두 개, 사용자 토큰은 메서드 인자로 보내므로 OAuth2 인터셉터가 없고, 응답이 camelCase 라 Boot 기본 컨버터 사용.
 * 자격 증명이 비어도 경고만 남기고 기동하며, 실제 호출이 {@code 401} 로 실패
 */
@Slf4j
@Configuration
@ImportHttpServices(group = SolvedAcClientConfig.GROUP_NAME, basePackageClasses = SolvedAcUserApi.class)
public class SolvedAcClientConfig {

    /** {@code @ImportHttpServices} 그룹명이자 {@code spring.http.serviceclient} 아래 키 */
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

    /** 클라이언트 테스트가 {@code MockRestServiceServer} 에 물린 빌더에도 같은 설정을 적용할 수 있도록 분리 */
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
