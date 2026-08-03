package com.hiarc.hiarc.global.security.oauth2;

import static com.hiarc.hiarc.global.security.oauth2.CookieOAuth2AuthorizationRequestRepository.AUTHORIZATION_REQUEST_COOKIE_NAME;
import static com.hiarc.hiarc.global.security.oauth2.CookieOAuth2AuthorizationRequestRepository.TARGET_URL_COOKIE_NAME;
import static org.assertj.core.api.Assertions.assertThat;

import jakarta.servlet.http.Cookie;
import java.util.List;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpHeaders;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.security.oauth2.core.endpoint.OAuth2AuthorizationRequest;

/**
 * {@link CookieOAuth2AuthorizationRequestRepository} 단위 테스트.
 *
 * <p>STATELESS 세션에서 PKCE code_verifier 가 인가 왕복 동안 살아남아야 하므로 저장→복원 왕복이 핵심이다. target_url 쿠키가 인가 요청 제거
 * 시점에 함께 지워지지 않는 것도 함께 고정한다(성공 핸들러가 아직 읽어야 한다).
 */
class CookieOAuth2AuthorizationRequestRepositoryTest {

    private final CookieOAuth2AuthorizationRequestRepository repository =
            new CookieOAuth2AuthorizationRequestRepository();

    private OAuth2AuthorizationRequest authorizationRequest() {
        return OAuth2AuthorizationRequest.authorizationCode()
                .authorizationUri("https://op.example.com/api/o/authorize")
                .clientId("test-client")
                .redirectUri("https://api.hiarc.test/login/oauth2/code/linearsolve")
                .scopes(java.util.Set.of("openid", "profile"))
                .state("state-123")
                .attributes(java.util.Map.of("registration_id", "linearsolve"))
                .additionalParameters(java.util.Map.of("code_challenge", "abc", "code_challenge_method", "S256"))
                .build();
    }

    /** Set-Cookie 헤더로 나간 쿠키를 다음 요청에 실어 준다(브라우저 왕복 시뮬레이션). */
    private MockHttpServletRequest requestWithCookiesFrom(MockHttpServletResponse response) {
        MockHttpServletRequest request = new MockHttpServletRequest();
        List<String> setCookies = response.getHeaders(HttpHeaders.SET_COOKIE);
        for (String setCookie : setCookies) {
            String pair = setCookie.split(";", 2)[0];
            int eq = pair.indexOf('=');
            request.setCookies(append(request.getCookies(), new Cookie(pair.substring(0, eq), pair.substring(eq + 1))));
        }
        return request;
    }

    private Cookie[] append(Cookie[] existing, Cookie cookie) {
        if (existing == null) {
            return new Cookie[] {cookie};
        }
        Cookie[] result = java.util.Arrays.copyOf(existing, existing.length + 1);
        result[existing.length] = cookie;
        return result;
    }

    private String setCookieHeaderFor(MockHttpServletResponse response, String name) {
        return response.getHeaders(HttpHeaders.SET_COOKIE).stream()
                .filter(header -> header.startsWith(name + "="))
                .reduce((first, second) -> second) // 같은 이름이 여러 번 나가면 마지막 것이 유효하다
                .orElse(null);
    }

    @Test
    @DisplayName("저장한 authorization request 를 그대로 복원한다")
    void saveAndLoadRoundTrip() {
        MockHttpServletResponse response = new MockHttpServletResponse();
        OAuth2AuthorizationRequest saved = authorizationRequest();

        repository.saveAuthorizationRequest(saved, new MockHttpServletRequest(), response);
        OAuth2AuthorizationRequest loaded = repository.loadAuthorizationRequest(requestWithCookiesFrom(response));

        assertThat(loaded).isNotNull();
        assertThat(loaded.getState()).isEqualTo("state-123");
        assertThat(loaded.getRedirectUri()).isEqualTo("https://api.hiarc.test/login/oauth2/code/linearsolve");
        assertThat(loaded.getAdditionalParameters()).containsEntry("code_challenge_method", "S256");
        assertThat(loaded.getAttributes()).containsEntry("registration_id", "linearsolve");
    }

    @Test
    @DisplayName("쿠키는 HttpOnly·Secure·SameSite=Lax 로 180초만 유지된다")
    void cookieAttributes() {
        MockHttpServletResponse response = new MockHttpServletResponse();

        repository.saveAuthorizationRequest(authorizationRequest(), new MockHttpServletRequest(), response);

        String header = setCookieHeaderFor(response, AUTHORIZATION_REQUEST_COOKIE_NAME);
        assertThat(header)
                .contains("HttpOnly")
                .contains("Secure")
                .contains("SameSite=Lax")
                .contains("Max-Age=180");
    }

    @Test
    @DisplayName("target_url 파라미터는 redirect_uri 가 아니라 별도 쿠키로 저장된다")
    void targetUrlStoredInSeparateCookie() {
        MockHttpServletRequest request = new MockHttpServletRequest();
        request.setParameter("target_url", "https://hiarc-official.com");
        MockHttpServletResponse response = new MockHttpServletResponse();

        repository.saveAuthorizationRequest(authorizationRequest(), request, response);

        assertThat(repository.loadTargetUrl(requestWithCookiesFrom(response))).contains("https://hiarc-official.com");
        // redirect_uri 는 저장 과정에서 손대지 않는다 (완전 일치 요구)
        assertThat(repository
                        .loadAuthorizationRequest(requestWithCookiesFrom(response))
                        .getRedirectUri())
                .isEqualTo("https://api.hiarc.test/login/oauth2/code/linearsolve");
    }

    @Test
    @DisplayName("target_url 파라미터가 없으면 해당 쿠키를 만들지 않는다")
    void noTargetUrlCookieWhenParameterAbsent() {
        MockHttpServletResponse response = new MockHttpServletResponse();

        repository.saveAuthorizationRequest(authorizationRequest(), new MockHttpServletRequest(), response);

        assertThat(setCookieHeaderFor(response, TARGET_URL_COOKIE_NAME)).isNull();
    }

    @Test
    @DisplayName("remove 는 저장값을 돌려주고 인가 요청 쿠키만 만료시킨다")
    void removeExpiresOnlyAuthorizationRequestCookie() {
        MockHttpServletRequest saveRequest = new MockHttpServletRequest();
        saveRequest.setParameter("target_url", "https://hiarc-official.com");
        MockHttpServletResponse saveResponse = new MockHttpServletResponse();
        repository.saveAuthorizationRequest(authorizationRequest(), saveRequest, saveResponse);

        MockHttpServletRequest callback = requestWithCookiesFrom(saveResponse);
        MockHttpServletResponse callbackResponse = new MockHttpServletResponse();
        OAuth2AuthorizationRequest removed = repository.removeAuthorizationRequest(callback, callbackResponse);

        assertThat(removed).isNotNull();
        assertThat(removed.getState()).isEqualTo("state-123");
        assertThat(setCookieHeaderFor(callbackResponse, AUTHORIZATION_REQUEST_COOKIE_NAME))
                .contains("Max-Age=0");
        // 성공 핸들러가 아직 읽어야 하므로 target_url 은 살아 있어야 한다
        assertThat(setCookieHeaderFor(callbackResponse, TARGET_URL_COOKIE_NAME)).isNull();
    }

    @Test
    @DisplayName("expireTargetUrl 은 복귀 주소 쿠키를 만료시킨다")
    void expireTargetUrl() {
        MockHttpServletResponse response = new MockHttpServletResponse();

        repository.expireTargetUrl(response);

        assertThat(setCookieHeaderFor(response, TARGET_URL_COOKIE_NAME)).contains("Max-Age=0");
    }

    @Test
    @DisplayName("null 을 저장하면 두 쿠키를 모두 만료시킨다")
    void saveNullExpiresBothCookies() {
        MockHttpServletResponse response = new MockHttpServletResponse();

        repository.saveAuthorizationRequest(null, new MockHttpServletRequest(), response);

        assertThat(setCookieHeaderFor(response, AUTHORIZATION_REQUEST_COOKIE_NAME))
                .contains("Max-Age=0");
        assertThat(setCookieHeaderFor(response, TARGET_URL_COOKIE_NAME)).contains("Max-Age=0");
    }

    @Test
    @DisplayName("경로·쿼리가 붙은 복귀 주소도 그대로 왕복한다")
    void targetUrlWithPathRoundTrips() {
        MockHttpServletRequest request = new MockHttpServletRequest();
        request.setParameter("target_url", "https://hiarc-official.com/study/12?tab=board&sort=new");
        MockHttpServletResponse response = new MockHttpServletResponse();

        repository.saveAuthorizationRequest(authorizationRequest(), request, response);

        assertThat(repository.loadTargetUrl(requestWithCookiesFrom(response)))
                .contains("https://hiarc-official.com/study/12?tab=board&sort=new");
    }

    @Test
    @DisplayName("','·';' 가 섞인 복귀 주소도 예외 없이 저장된다 — 인코딩하지 않으면 여기서 인가 시작이 죽는다")
    void targetUrlWithCookieUnsafeCharsIsStored() {
        MockHttpServletRequest request = new MockHttpServletRequest();
        // ',' 와 ';' 는 RFC 3986 sub-delims 라 URL 에 인코딩 없이 들어올 수 있지만 cookie-octet 위반이다.
        String targetUrl = "https://hiarc-official.com/study;id=12?tags=algo,ps";
        request.setParameter("target_url", targetUrl);
        MockHttpServletResponse response = new MockHttpServletResponse();

        repository.saveAuthorizationRequest(authorizationRequest(), request, response);

        assertThat(setCookieHeaderFor(response, TARGET_URL_COOKIE_NAME)).isNotNull();
        assertThat(repository.loadTargetUrl(requestWithCookiesFrom(response))).contains(targetUrl);
    }

    @Test
    @DisplayName("길이 상한을 넘는 복귀 주소는 저장하지 않는다")
    void oversizedTargetUrlIsNotStored() {
        MockHttpServletRequest request = new MockHttpServletRequest();
        request.setParameter("target_url", "https://hiarc-official.com/" + "a".repeat(512));
        MockHttpServletResponse response = new MockHttpServletResponse();

        repository.saveAuthorizationRequest(authorizationRequest(), request, response);

        assertThat(setCookieHeaderFor(response, TARGET_URL_COOKIE_NAME)).isNull();
    }

    @Test
    @DisplayName("복귀 주소 쿠키가 손상되었으면 빈 값으로 취급한다")
    void corruptedTargetUrlCookieYieldsEmpty() {
        MockHttpServletRequest forged = new MockHttpServletRequest();
        forged.setCookies(new Cookie(TARGET_URL_COOKIE_NAME, "%zz"));

        assertThat(repository.loadTargetUrl(forged)).isEmpty();
    }

    @Test
    @DisplayName("쿠키가 없거나 위조되었으면 null 을 반환한다")
    void invalidCookieYieldsNull() {
        assertThat(repository.loadAuthorizationRequest(new MockHttpServletRequest()))
                .isNull();

        MockHttpServletRequest forged = new MockHttpServletRequest();
        forged.setCookies(new Cookie(AUTHORIZATION_REQUEST_COOKIE_NAME, "not-a-serialized-object"));
        assertThat(repository.loadAuthorizationRequest(forged)).isNull();
    }
}
