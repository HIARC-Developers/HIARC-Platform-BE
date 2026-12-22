package com.hiarc.hiarc.global.security.oauth2;

import com.hiarc.hiarc.global.common.apiPayload.code.status.ErrorStatus;
import com.hiarc.hiarc.global.common.exception.GeneralException;
import jakarta.servlet.http.Cookie;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.ObjectInputFilter;
import java.io.ObjectInputStream;
import java.io.ObjectOutputStream;
import java.net.URLDecoder;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.util.Base64;
import java.util.Optional;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpHeaders;
import org.springframework.http.ResponseCookie;
import org.springframework.security.oauth2.client.web.AuthorizationRequestRepository;
import org.springframework.security.oauth2.core.endpoint.OAuth2AuthorizationRequest;
import org.springframework.stereotype.Component;
import org.springframework.web.util.WebUtils;

/**
 * authorization request 를 세션이 아니라 쿠키에 보관하는 저장소.
 *
 * <p>세션 정책이 STATELESS 이므로 기본 구현({@code HttpSessionOAuth2AuthorizationRequestRepository})을 쓸 수 없다. PKCE
 * {@code code_verifier} 와 {@code state}·{@code nonce} 가 인가 왕복 동안 보존되어야 하므로 직렬화해 쿠키에 담는다.
 *
 * <p>프론트 복귀 주소({@code target_url})는 <b>redirect_uri 에 붙이지 않고</b> 별도 쿠키로 나른다 — 인가 서버는 redirect_uri 를
 * 문자 단위로 완전 일치 비교하기 때문이다. 이 쿠키는 인가 요청 제거 시점이 아니라 성공 핸들러가 소비한 뒤 만료된다.
 *
 * <p>복귀 주소는 오리진뿐 아니라 경로·쿼리까지 담으므로 쿠키에 넣기 전에 퍼센트 인코딩한다. {@code ResponseCookie} 는 {@code ','} 와 {@code ';'} 를
 * cookie-octet 위반으로 보고 {@link IllegalArgumentException} 을 던지는데, 이 둘은 RFC 3986 의 sub-delims 라 URL 경로·쿼리에
 * 인코딩 없이 들어올 수 있다(예: {@code ?tags=algo,ps}). 인코딩하지 않으면 그런 딥링크 하나에 인가 시작이 500 으로 죽는다.
 */
@Slf4j
@Component
public class CookieOAuth2AuthorizationRequestRepository
        implements AuthorizationRequestRepository<OAuth2AuthorizationRequest> {

    public static final String AUTHORIZATION_REQUEST_COOKIE_NAME = "oauth2_auth_request";
    public static final String TARGET_URL_COOKIE_NAME = "oauth2_target_url";
    public static final String TARGET_URL_PARAMETER = "target_url";

    /** 인가 왕복은 수 초~수십 초면 끝나므로 짧게 유지 */
    private static final long COOKIE_MAX_AGE_SECONDS = 180L;

    /**
     * 쿠키 4KB 한도를 {@code oauth2_auth_request} 와 나눠 쓰기 위한 복귀 주소 원문 길이 상한.
     * 초과하면 로그인을 막는 대신 복귀 주소를 저장하지 않고, 성공 핸들러가 기본 오리진으로 폴백
     */
    private static final int MAX_TARGET_URL_LENGTH = 512;

    /**
     * 쿠키 값은 클라이언트가 조작할 수 있으므로 역직렬화 대상을 화이트리스트로 제한.
     * OAuth2AuthorizationRequest 는 문자열·컬렉션과 oauth2 core 타입(AuthorizationGrantType 등)만 보유
     */
    private static final ObjectInputFilter DESERIALIZATION_FILTER = ObjectInputFilter.Config.createFilter(
            "org.springframework.security.oauth2.core.**;java.util.**;java.lang.**;!*");

    @Override
    public OAuth2AuthorizationRequest loadAuthorizationRequest(HttpServletRequest request) {
        return readCookie(request, AUTHORIZATION_REQUEST_COOKIE_NAME)
                .map(this::deserialize)
                .orElse(null);
    }

    @Override
    public void saveAuthorizationRequest(
            OAuth2AuthorizationRequest authorizationRequest, HttpServletRequest request, HttpServletResponse response) {
        if (authorizationRequest == null) {
            expireCookie(response, AUTHORIZATION_REQUEST_COOKIE_NAME);
            expireCookie(response, TARGET_URL_COOKIE_NAME);
            return;
        }

        addCookie(response, AUTHORIZATION_REQUEST_COOKIE_NAME, serialize(authorizationRequest));

        String targetUrl = request.getParameter(TARGET_URL_PARAMETER);
        if (targetUrl == null || targetUrl.isBlank()) {
            return;
        }
        if (targetUrl.length() > MAX_TARGET_URL_LENGTH) {
            log.warn("target_url 이 길이 상한({})을 넘어 저장하지 않는다: {}자", MAX_TARGET_URL_LENGTH, targetUrl.length());
            return;
        }
        addCookie(response, TARGET_URL_COOKIE_NAME, URLEncoder.encode(targetUrl, StandardCharsets.UTF_8));
    }

    @Override
    public OAuth2AuthorizationRequest removeAuthorizationRequest(
            HttpServletRequest request, HttpServletResponse response) {
        OAuth2AuthorizationRequest authorizationRequest = loadAuthorizationRequest(request);
        expireCookie(response, AUTHORIZATION_REQUEST_COOKIE_NAME);
        // 이 메서드 뒤에 호출되는 성공 핸들러가 복귀 주소를 읽어야 하므로 target_url 쿠키는 여기서 삭제 금지.
        // 소비 후 만료는 CustomOAuth2SuccessHandler 담당
        return authorizationRequest;
    }

    public Optional<String> loadTargetUrl(HttpServletRequest request) {
        return readCookie(request, TARGET_URL_COOKIE_NAME).flatMap(this::decodeTargetUrl);
    }

    /** 조작·손상된 쿠키는 복귀 주소가 없는 것과 동일하게 취급(성공 핸들러가 기본 오리진으로 폴백) */
    private Optional<String> decodeTargetUrl(String encoded) {
        try {
            return Optional.of(URLDecoder.decode(encoded, StandardCharsets.UTF_8))
                    .filter(value -> !value.isBlank());
        } catch (IllegalArgumentException e) {
            log.warn("target_url 쿠키 복원 실패 — 쿠키를 무시한다: {}", e.getMessage());
            return Optional.empty();
        }
    }

    /** 복귀 주소 소비 후 호출 */
    public void expireTargetUrl(HttpServletResponse response) {
        expireCookie(response, TARGET_URL_COOKIE_NAME);
    }

    private Optional<String> readCookie(HttpServletRequest request, String name) {
        return Optional.ofNullable(WebUtils.getCookie(request, name))
                .map(Cookie::getValue)
                .filter(value -> !value.isBlank());
    }

    private void addCookie(HttpServletResponse response, String name, String value) {
        response.addHeader(HttpHeaders.SET_COOKIE, baseCookie(name, value, COOKIE_MAX_AGE_SECONDS));
    }

    private void expireCookie(HttpServletResponse response, String name) {
        response.addHeader(HttpHeaders.SET_COOKIE, baseCookie(name, "", 0L));
    }

    /** 인가 서버의 콜백은 top-level GET 이동이라 SameSite=Lax 로 충분. None 은 CSRF 노출면만 넓히므로 사용하지 않음 */
    private String baseCookie(String name, String value, long maxAgeSeconds) {
        return ResponseCookie.from(name, value)
                .path("/")
                .maxAge(maxAgeSeconds)
                .httpOnly(true)
                .secure(true)
                .sameSite("Lax")
                .build()
                .toString();
    }

    private String serialize(OAuth2AuthorizationRequest authorizationRequest) {
        try (ByteArrayOutputStream bytes = new ByteArrayOutputStream();
                ObjectOutputStream out = new ObjectOutputStream(bytes)) {
            out.writeObject(authorizationRequest);
            out.flush();
            return Base64.getUrlEncoder().withoutPadding().encodeToString(bytes.toByteArray());
        } catch (IOException e) {
            log.error("authorization request 직렬화 실패", e);
            throw new GeneralException(ErrorStatus.INTERNAL_SERVER_ERROR);
        }
    }

    private OAuth2AuthorizationRequest deserialize(String value) {
        try (ObjectInputStream in = new ObjectInputStream(
                new ByteArrayInputStream(Base64.getUrlDecoder().decode(value)))) {
            in.setObjectInputFilter(DESERIALIZATION_FILTER);
            return (OAuth2AuthorizationRequest) in.readObject();
        } catch (IllegalArgumentException | IOException | ClassNotFoundException | ClassCastException e) {
            // 위조·손상된 쿠키는 인가 요청이 없는 것과 동일하게 취급(Spring 이 authorization_request_not_found 로 처리)
            log.warn("authorization request 쿠키 복원 실패 — 쿠키를 무시한다: {}", e.getMessage());
            return null;
        }
    }
}
