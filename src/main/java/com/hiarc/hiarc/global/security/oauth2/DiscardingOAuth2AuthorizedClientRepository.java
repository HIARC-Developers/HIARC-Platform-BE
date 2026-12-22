package com.hiarc.hiarc.global.security.oauth2;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.security.core.Authentication;
import org.springframework.security.oauth2.client.OAuth2AuthorizedClient;
import org.springframework.security.oauth2.client.web.OAuth2AuthorizedClientRepository;

/**
 * 지정하지 않으면 로그인 필터가 {@code OAuth2AuthorizedClientService} 빈에 solved.ac 액세스·리프레시 토큰을 보관.
 * 사용자 토큰은 {@code /me} 한 번에만 쓰고 이후 자체 JWT 로 인증하므로 서버 메모리에도 남기지 않음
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
        // 보관하지 않음
    }

    @Override
    public void removeAuthorizedClient(
            String clientRegistrationId,
            Authentication principal,
            HttpServletRequest request,
            HttpServletResponse response) {
        // 보관한 것이 없음
    }
}
