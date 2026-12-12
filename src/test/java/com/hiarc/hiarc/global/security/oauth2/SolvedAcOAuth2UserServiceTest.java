package com.hiarc.hiarc.global.security.oauth2;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.hiarc.hiarc.domain.member.application.MemberV3Service;
import com.hiarc.hiarc.domain.member.domain.MemberV3;
import com.hiarc.hiarc.domain.member.domain.SolvedAcMemberInfo;
import com.hiarc.hiarc.global.solvedac.SolvedAcAccount;
import com.hiarc.hiarc.global.solvedac.SolvedAcFacade;
import com.hiarc.hiarc.global.solvedac.exception.SolvedAcAuthException;
import com.hiarc.hiarc.global.solvedac.exception.SolvedAcUnavailableException;
import com.hiarc.hiarc.support.fixture.MemberFixture;
import java.time.Instant;
import java.time.OffsetDateTime;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.security.oauth2.client.registration.ClientRegistration;
import org.springframework.security.oauth2.client.userinfo.OAuth2UserRequest;
import org.springframework.security.oauth2.core.AuthorizationGrantType;
import org.springframework.security.oauth2.core.ClientAuthenticationMethod;
import org.springframework.security.oauth2.core.OAuth2AccessToken;
import org.springframework.security.oauth2.core.OAuth2AuthenticationException;
import org.springframework.security.oauth2.core.user.OAuth2User;

/**
 * {@link SolvedAcOAuth2UserService} 단위 테스트.
 *
 * <p>토큰 교환 뒤 {@code /me} 결과로 회원을 정하는 경로와, solved.ac 호출 실패가 로그인 실패({@link OAuth2AuthenticationException})로
 * 바뀌는지를 고정한다. 실제 solved.ac 는 호출하지 않는다.
 */
@ExtendWith(MockitoExtension.class)
class SolvedAcOAuth2UserServiceTest {

    private static final String USER_TOKEN = "user-access-token";

    @Mock
    private SolvedAcFacade solvedAcFacade;

    @Mock
    private MemberV3Service memberV3Service;

    @InjectMocks
    private SolvedAcOAuth2UserService service;

    private static OAuth2UserRequest userRequest() {
        ClientRegistration registration = ClientRegistration.withRegistrationId("solvedac")
                .clientId("test-client-id")
                .clientSecret("test-client-secret")
                .clientAuthenticationMethod(ClientAuthenticationMethod.CLIENT_SECRET_BASIC)
                .authorizationGrantType(AuthorizationGrantType.AUTHORIZATION_CODE)
                .redirectUri("{baseUrl}/login/oauth2/code/{registrationId}")
                .scope("profile")
                .authorizationUri("https://solved.ac/oauth/authorize")
                .tokenUri("https://solved.ac/api/v4/oauth/token")
                .userInfoUri("https://solved.ac/api/v4/me")
                .userNameAttributeName("id")
                .build();
        OAuth2AccessToken token = new OAuth2AccessToken(
                OAuth2AccessToken.TokenType.BEARER,
                USER_TOKEN,
                Instant.now(),
                Instant.now().plusSeconds(3600));
        return new OAuth2UserRequest(registration, token);
    }

    @Test
    @DisplayName("/me 의 계정 번호와 핸들로 회원을 정하고, 그 회원을 principal 로 돌려준다")
    void resolvesMemberFromMe() {
        MemberV3 member = MemberFixture.regular(1_000_000L, "tourist");
        when(solvedAcFacade.fetchMe(USER_TOKEN)).thenReturn(new SolvedAcAccount(123L, "tourist"));
        when(memberV3Service.fetchOrCreateFromSolvedAc(new SolvedAcMemberInfo(123L, "tourist")))
                .thenReturn(member);

        OAuth2User user = service.loadUser(userRequest());

        assertThat(user).isInstanceOf(MemberPrincipal.class);
        assertThat(((MemberPrincipal) user).getMember()).isSameAs(member);
        assertThat(user.getAuthorities()).isEmpty();
        assertThat(user.getAttributes()).as("사용자 토큰은 principal 속성에 싣지 않는다").doesNotContainValue(USER_TOKEN);
    }

    @Test
    @DisplayName("solved.ac 가 응답하지 않으면 로그인 실패로 바꾸고 회원을 만들지 않는다")
    void unavailableBecomesAuthenticationFailure() {
        when(solvedAcFacade.fetchMe(USER_TOKEN)).thenThrow(new SolvedAcUnavailableException());

        assertThatThrownBy(() -> service.loadUser(userRequest()))
                .isInstanceOf(OAuth2AuthenticationException.class)
                .extracting(e -> ((OAuth2AuthenticationException) e).getError().getErrorCode())
                .isEqualTo(SolvedAcOAuth2UserService.INVALID_USER_INFO_RESPONSE);
        verify(memberV3Service, never()).fetchOrCreateFromSolvedAc(any());
    }

    @Test
    @DisplayName("사용자 토큰이 거부되어도 로그인 실패로 바꾼다")
    void authFailureBecomesAuthenticationFailure() {
        when(solvedAcFacade.fetchMe(USER_TOKEN)).thenThrow(new SolvedAcAuthException());

        assertThatThrownBy(() -> service.loadUser(userRequest())).isInstanceOf(OAuth2AuthenticationException.class);
        verify(memberV3Service, never()).fetchOrCreateFromSolvedAc(any());
    }

    @Test
    @DisplayName("동시 로그인으로 회원 저장이 유니크 인덱스에 걸리면 500 대신 로그인 실패로 바꾼다")
    void uniqueConflictBecomesAuthenticationFailure() {
        when(solvedAcFacade.fetchMe(USER_TOKEN)).thenReturn(new SolvedAcAccount(123L, "tourist"));
        when(memberV3Service.fetchOrCreateFromSolvedAc(new SolvedAcMemberInfo(123L, "tourist")))
                .thenThrow(new DataIntegrityViolationException("ux_member_v3_solvedac_user_id"));

        assertThatThrownBy(() -> service.loadUser(userRequest()))
                .isInstanceOf(OAuth2AuthenticationException.class)
                .extracting(e -> ((OAuth2AuthenticationException) e).getError().getErrorCode())
                .isEqualTo(SolvedAcOAuth2UserService.MEMBER_CONFLICT);
    }

    @Test
    @DisplayName("핸들이 비어 있는 회원으로 만든 principal 도 속성을 꺼낼 때 터지지 않는다")
    void attributesWithoutHandle() {
        MemberV3 member = MemberFixture.regular(1_000_000L, "tourist");
        member.releaseHandle(OffsetDateTime.now());

        OAuth2User user = new SolvedAcOAuth2User(member);

        assertThat(user.getAttributes()).containsKey("id").doesNotContainKey("handle");
    }
}
