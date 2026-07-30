package com.hiarc.hiarc.global.security.oauth2;

import com.hiarc.hiarc.domain.member.application.MemberService;
import com.hiarc.hiarc.domain.member.domain.Member;
import com.hiarc.hiarc.global.common.apiPayload.code.status.ErrorStatus;
import com.hiarc.hiarc.global.common.exception.GeneralException;
import lombok.RequiredArgsConstructor;
import org.springframework.security.oauth2.client.oidc.userinfo.OidcUserRequest;
import org.springframework.security.oauth2.client.oidc.userinfo.OidcUserService;
import org.springframework.security.oauth2.core.OAuth2AuthenticationException;
import org.springframework.security.oauth2.core.oidc.user.OidcUser;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

/**
 * id_token 클레임만으로 회원을 확정하는 OIDC 유저 서비스.
 *
 * <p>{@code profile} 스코프를 요청하면 handle 이 id_token 에 실려 오므로 userinfo 왕복이 필요 없다. provider 가 주는 정보는
 * {@code sub} 와 {@code handle} 뿐이며 이메일은 오지 않는다 — 이메일은 별도 홍익대 이메일 인증으로 확보한다.
 */
@Service
@RequiredArgsConstructor
public class CustomOidcUserService extends OidcUserService {

    private static final String HANDLE_CLAIM = "handle";
    /** LinearSolve 는 handle 과 동일한 값을 표준 클레임으로도 내려준다. */
    private static final String PREFERRED_USERNAME_CLAIM = "preferred_username";

    private final MemberService memberService;

    @Override
    public OidcUser loadUser(OidcUserRequest userRequest) throws OAuth2AuthenticationException {
        OidcUser oidcUser = super.loadUser(userRequest);

        Member member =
                memberService.fetchOrCreateFromOidc(new OidcMemberInfo(oidcUser.getSubject(), extractHandle(oidcUser)));

        return new CustomOidcUser(oidcUser, member);
    }

    private String extractHandle(OidcUser oidcUser) {
        String handle = oidcUser.getClaimAsString(HANDLE_CLAIM);
        if (!StringUtils.hasText(handle)) {
            handle = oidcUser.getClaimAsString(PREFERRED_USERNAME_CLAIM);
        }
        if (!StringUtils.hasText(handle)) {
            // handle 이 없으면 계정 매핑(§3.3)이 성립하지 않으므로 로그인 자체를 중단한다.
            throw new GeneralException(ErrorStatus.OIDC_HANDLE_CLAIM_MISSING);
        }
        return handle;
    }
}
