package com.hiarc.hiarc.global.linearsolve.api;

import com.hiarc.hiarc.global.linearsolve.support.LinearSolveJsonMappers;
import org.springframework.http.converter.json.JacksonJsonHttpMessageConverter;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.support.RestClientAdapter;
import org.springframework.web.service.invoker.HttpServiceProxyFactory;
import tools.jackson.databind.json.JsonMapper;

/**
 * {@code @HttpExchange} 프록시를 스프링 컨텍스트 없이 조립해 {@link MockRestServiceServer} 에 물린다.
 *
 * <p>이 저장소의 규칙대로 <b>테스트는 실제 네트워크로 나가지 않는다</b>. base URL 도 도달 불가 호스트를 쓴다.
 *
 * <p>메시지 컨버터는 운영과 같은 {@link LinearSolveJsonMappers#snakeCase} 를 쓴다 — 골든 페이로드 테스트가 실제 매핑을 검증하게 하려는
 * 의도다.
 */
final class LinearSolveApiTestSupport {

    /** 운영 base-url 과 형태만 같은 더미. {@link MockRestServiceServer} 가 가로채므로 호출은 나가지 않는다. */
    static final String BASE_URL = "https://partner.invalid/api/partner/v1";

    private LinearSolveApiTestSupport() {}

    record Fixture(MockRestServiceServer server, RestClient.Builder builder) {

        <T> T createClient(Class<T> apiType) {
            return HttpServiceProxyFactory.builderFor(RestClientAdapter.create(builder.build()))
                    .build()
                    .createClient(apiType);
        }
    }

    static Fixture newFixture() {
        JsonMapper snakeCaseMapper =
                LinearSolveJsonMappers.snakeCase(JsonMapper.builder().build());
        RestClient.Builder builder = RestClient.builder()
                .baseUrl(BASE_URL)
                .configureMessageConverters(converters ->
                        converters.withJsonConverter(new JacksonJsonHttpMessageConverter(snakeCaseMapper)));
        MockRestServiceServer server = MockRestServiceServer.bindTo(builder).build();
        return new Fixture(server, builder);
    }
}
