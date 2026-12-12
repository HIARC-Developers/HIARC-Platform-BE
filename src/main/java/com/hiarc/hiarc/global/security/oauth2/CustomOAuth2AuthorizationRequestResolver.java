package com.hiarc.hiarc.global.security.oauth2;

import jakarta.servlet.http.HttpServletRequest;
import lombok.extern.slf4j.Slf4j;
import org.springframework.security.oauth2.client.registration.ClientRegistrationRepository;
import org.springframework.security.oauth2.client.web.DefaultOAuth2AuthorizationRequestResolver;
import org.springframework.security.oauth2.client.web.OAuth2AuthorizationRequestCustomizers;
import org.springframework.security.oauth2.client.web.OAuth2AuthorizationRequestResolver;
import org.springframework.security.oauth2.core.endpoint.OAuth2AuthorizationRequest;
import org.springframework.stereotype.Component;

/**
 * 인가 요청에 PKCE(S256)를 강제하는 리졸버.
 *
 * <p>solved.ac 는 PKCE(S256)를 지원한다. Spring 은 public client 에만 PKCE 를 자동 적용하는데, 우리 등록 정보는 client_secret 을
 * 갖는 confidential client 이므로 여기서 명시적으로 켠다. 인가 코드가 새어도 {@code code_verifier} 없이는 토큰으로 바꿀 수 없다.
 *
 * <p><b>redirect_uri 는 절대 가공하지 않는다.</b> 예전에는 {@code target_url} 을 쿼리로 덧붙였는데, 인가 서버는 등록된 값과 문자 단위로
 * 완전 일치할 때만 인가하므로 그대로 두면 인가가 거부된다. 복귀 주소는 {@link CookieOAuth2AuthorizationRequestRepository} 가 별도 쿠키로
 * 나른다.
 */
@Slf4j
@Component
public class CustomOAuth2AuthorizationRequestResolver implements OAuth2AuthorizationRequestResolver {

    private final DefaultOAuth2AuthorizationRequestResolver delegate;

    public CustomOAuth2AuthorizationRequestResolver(ClientRegistrationRepository clientRegistrationRepository) {
        this.delegate =
                new DefaultOAuth2AuthorizationRequestResolver(clientRegistrationRepository, "/oauth2/authorization");
        this.delegate.setAuthorizationRequestCustomizer(OAuth2AuthorizationRequestCustomizers.withPkce());
    }

    @Override
    public OAuth2AuthorizationRequest resolve(HttpServletRequest request) {
        return delegate.resolve(request);
    }

    @Override
    public OAuth2AuthorizationRequest resolve(HttpServletRequest request, String clientRegistrationId) {
        return delegate.resolve(request, clientRegistrationId);
    }
}
