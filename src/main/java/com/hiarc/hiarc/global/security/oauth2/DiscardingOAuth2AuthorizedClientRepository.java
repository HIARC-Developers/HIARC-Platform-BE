package com.hiarc.hiarc.global.security.oauth2;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.security.core.Authentication;
import org.springframework.security.oauth2.client.OAuth2AuthorizedClient;
import org.springframework.security.oauth2.client.web.OAuth2AuthorizedClientRepository;

/**
 * 로그인 뒤 solved.ac 사용자 토큰을 보관하지 않는 저장소.
 *
 * <p>지정하지 않으면 로그인 필터는 컨텍스트의 {@code OAuth2AuthorizedClientService} 빈에 액세스·리프레시 토큰을 넣는다. 우리는 토큰을
 * {@code /me} 한 번에만 쓰고 그 뒤로는 자체 JWT 로 인증하므로, 서버 메모리에도 남길 이유가 없다.
 */
public class DiscardingOAuth2AuthorizedClientRepository implements OAuth2AuthorizedClientRepository {

    @Override
    public <T extends OAuth2AuthorizedClient> T loadAuthorizedClient(
            String clientRegistrationId, Authentication principal, HttpServletRequest request) {
        return null;
    }

    @Override
    public void saveAuthorizedClient(
            OAuth2AuthorizedClient authorizedClient,
            Authentication principal,
            HttpServletRequest request,
            HttpServletResponse response) {
        // 보관하지 않는다.
    }

    @Override
    public void removeAuthorizedClient(
            String clientRegistrationId,
            Authentication principal,
            HttpServletRequest request,
            HttpServletResponse response) {
        // 보관한 것이 없다.
    }
}
