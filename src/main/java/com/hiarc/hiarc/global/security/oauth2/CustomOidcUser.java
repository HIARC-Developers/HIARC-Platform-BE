package com.hiarc.hiarc.global.security.oauth2;

import com.hiarc.hiarc.domain.member.domain.Member;
import lombok.Getter;
import org.springframework.security.oauth2.core.oidc.IdTokenClaimNames;
import org.springframework.security.oauth2.core.oidc.user.DefaultOidcUser;
import org.springframework.security.oauth2.core.oidc.user.OidcUser;

/** OIDC 로그인 principal — id_token 클레임에 우리 {@link Member} 를 얹은 것. */
@Getter
public class CustomOidcUser extends DefaultOidcUser implements MemberPrincipal {

    private final Member member;

    public CustomOidcUser(OidcUser oidcUser, Member member) {
        // 이름 속성은 항상 sub — handle 은 표시·매칭용이라 식별자로 쓰지 않는다.
        super(oidcUser.getAuthorities(), oidcUser.getIdToken(), oidcUser.getUserInfo(), IdTokenClaimNames.SUB);
        this.member = member;
    }
}
