package com.hiarc.hiarc.global.security.oauth2;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.BDDMockito.given;

import com.hiarc.hiarc.domain.member.application.MemberService;
import com.hiarc.hiarc.domain.member.domain.Member;
import com.hiarc.hiarc.global.common.apiPayload.code.status.ErrorStatus;
import com.hiarc.hiarc.global.common.exception.GeneralException;
import com.hiarc.hiarc.support.fixture.MemberFixture;
import java.time.Instant;
import java.util.Map;
import java.util.Set;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.oauth2.client.oidc.userinfo.OidcUserRequest;
import org.springframework.security.oauth2.client.registration.ClientRegistration;
import org.springframework.security.oauth2.core.AuthorizationGrantType;
import org.springframework.security.oauth2.core.ClientAuthenticationMethod;
import org.springframework.security.oauth2.core.OAuth2AccessToken;
import org.springframework.security.oauth2.core.oidc.OidcIdToken;
import org.springframework.security.oauth2.core.oidc.user.OidcUser;

/**
 * {@link CustomOidcUserService} 단위 테스트.
 *
 * <p>등록 정보에 userinfo endpoint 를 두지 않아 {@code OidcUserService} 가 userinfo 왕복을 건너뛰게 한다 — 실제 OP 를 호출하지 않고
 * id_token 클레임만으로 검증한다(§1: 실제 LinearSolve OP 호출 금지).
 */
@ExtendWith(MockitoExtension.class)
class CustomOidcUserServiceTest {

    @Mock
    private MemberService memberService;

    @InjectMocks
    private CustomOidcUserService customOidcUserService;

    private static ClientRegistration registration() {
        return ClientRegistration.withRegistrationId("linearsolve")
                .clientId("test-client-id")
                .clientSecret("test-client-secret")
                .clientAuthenticationMethod(ClientAuthenticationMethod.CLIENT_SECRET_BASIC)
                .authorizationGrantType(AuthorizationGrantType.AUTHORIZATION_CODE)
                .redirectUri("https://api.hiarc.test/login/oauth2/code/linearsolve")
                .scope("openid", "profile")
                .authorizationUri("https://op.example.com/api/o/authorize")
                .tokenUri("https://op.example.com/api/o/token")
                .jwkSetUri("https://op.example.com/api/o/jwks")
                .build();
    }

    private OidcUserRequest userRequest(Map<String, Object> extraClaims) {
        Instant now = Instant.now();
        OidcIdToken.Builder idToken = OidcIdToken.withTokenValue("id-token-value")
                .issuer("https://op.example.com/api/o")
                .subject("linearsolve-sub-1")
                .audience(Set.of("test-client-id"))
                .issuedAt(now)
                .expiresAt(now.plusSeconds(300));
        extraClaims.forEach(idToken::claim);

        OAuth2AccessToken accessToken = new OAuth2AccessToken(
                OAuth2AccessToken.TokenType.BEARER,
                "access-token",
                now,
                now.plusSeconds(300),
                Set.of("openid", "profile"));

        return new OidcUserRequest(registration(), accessToken, idToken.build());
    }

    @Test
    @DisplayName("sub와 handle 클레임으로 회원을 확정하고 MemberPrincipal 을 반환한다")
    void loadsMemberFromSubAndHandle() {
        Member member = MemberFixture.guest(1L);
        given(memberService.fetchOrCreateFromOidc(any())).willReturn(member);

        OidcUser loaded = customOidcUserService.loadUser(userRequest(Map.of("handle", "hiarc_handle")));

        ArgumentCaptor<OidcMemberInfo> captor = ArgumentCaptor.forClass(OidcMemberInfo.class);
        org.mockito.Mockito.verify(memberService).fetchOrCreateFromOidc(captor.capture());
        assertThat(captor.getValue().sub()).isEqualTo("linearsolve-sub-1");
        assertThat(captor.getValue().handle()).isEqualTo("hiarc_handle");

        assertThat(loaded).isInstanceOf(MemberPrincipal.class);
        assertThat(((MemberPrincipal) loaded).getMember()).isSameAs(member);
        assertThat(loaded.getName()).isEqualTo("linearsolve-sub-1");
    }

    @Test
    @DisplayName("handle 클레임이 없으면 preferred_username 을 사용한다")
    void fallsBackToPreferredUsername() {
        given(memberService.fetchOrCreateFromOidc(any())).willReturn(MemberFixture.guest(1L));

        customOidcUserService.loadUser(userRequest(Map.of("preferred_username", "fallback_handle")));

        ArgumentCaptor<OidcMemberInfo> captor = ArgumentCaptor.forClass(OidcMemberInfo.class);
        org.mockito.Mockito.verify(memberService).fetchOrCreateFromOidc(captor.capture());
        assertThat(captor.getValue().handle()).isEqualTo("fallback_handle");
    }

    @Test
    @DisplayName("handle 이 공백이면 preferred_username 으로 넘어간다")
    void blankHandleFallsBack() {
        given(memberService.fetchOrCreateFromOidc(any())).willReturn(MemberFixture.guest(1L));

        customOidcUserService.loadUser(userRequest(Map.of("handle", "   ", "preferred_username", "fallback_handle")));

        ArgumentCaptor<OidcMemberInfo> captor = ArgumentCaptor.forClass(OidcMemberInfo.class);
        org.mockito.Mockito.verify(memberService).fetchOrCreateFromOidc(captor.capture());
        assertThat(captor.getValue().handle()).isEqualTo("fallback_handle");
    }

    @Test
    @DisplayName("두 클레임이 모두 없으면 OIDC_HANDLE_CLAIM_MISSING 을 던진다")
    void missingHandleClaimThrows() {
        assertThatThrownBy(() -> customOidcUserService.loadUser(userRequest(Map.of())))
                .isInstanceOf(GeneralException.class)
                .extracting(exception -> ((GeneralException) exception).getCode())
                .isEqualTo(ErrorStatus.OIDC_HANDLE_CLAIM_MISSING);
    }
}
