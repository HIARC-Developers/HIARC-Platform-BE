package com.hiarc.hiarc.global.solvedac.api;

import com.hiarc.hiarc.global.config.SolvedAcClientConfig;
import com.hiarc.hiarc.global.properties.SolvedAcProperties;
import com.hiarc.hiarc.global.solvedac.support.SolvedAcErrorHandler;
import com.hiarc.hiarc.global.solvedac.support.SolvedAcRateLimitInterceptor;
import com.hiarc.hiarc.global.solvedac.support.SolvedAcRateLimiter;
import com.hiarc.hiarc.global.solvedac.support.SolvedAcTestClock;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.support.RestClientAdapter;
import org.springframework.web.service.invoker.HttpServiceProxyFactory;
import tools.jackson.databind.json.JsonMapper;

/**
 * solved.ac {@code @HttpExchange} 프록시를 스프링 컨텍스트 없이 조립해 {@link MockRestServiceServer} 에 물린다.
 *
 * <p>빌더에는 운영과 같은 {@link SolvedAcClientConfig#configure} 를 적용한다. 그래서 클라이언트 헤더 두 개·리미터 보정 인터셉터·오류 변환이
 * 운영과 같은 경로로 검증된다. 리미터는 가짜 시계로 돈다.
 *
 * <p>테스트는 실제 네트워크로 나가지 않는다. base URL 도 도달 불가 호스트다.
 */
public final class SolvedAcApiTestSupport {

    public static final String BASE_URL = "https://solvedac.invalid";
    public static final String CLIENT_ID = "test-solvedac-client-id";
    public static final String CLIENT_SECRET = "test-solvedac-client-secret";

    private SolvedAcApiTestSupport() {}

    public record Fixture(
            MockRestServiceServer server,
            RestClient.Builder builder,
            SolvedAcRateLimiter limiter,
            SolvedAcTestClock clock) {

        public <T> T createClient(Class<T> apiType) {
            return HttpServiceProxyFactory.builderFor(RestClientAdapter.create(builder.build()))
                    .build()
                    .createClient(apiType);
        }
    }

    /** 자격 증명이 있는 클라이언트. */
    public static Fixture newFixture() {
        return newFixture(CLIENT_ID, CLIENT_SECRET);
    }

    public static Fixture newFixture(String clientId, String clientSecret) {
        SolvedAcProperties properties =
                new SolvedAcProperties(clientId, clientSecret, SolvedAcTestClock.DEFAULT_RATE_LIMIT);
        SolvedAcTestClock clock = new SolvedAcTestClock();
        SolvedAcRateLimiter limiter = clock.newLimiter(properties.rateLimit());

        RestClient.Builder builder = RestClient.builder().baseUrl(BASE_URL);
        SolvedAcClientConfig.configure(
                builder,
                properties,
                new SolvedAcRateLimitInterceptor(limiter, properties),
                new SolvedAcErrorHandler(JsonMapper.builder().build()));
        MockRestServiceServer server = MockRestServiceServer.bindTo(builder).build();
        return new Fixture(server, builder, limiter, clock);
    }
}
