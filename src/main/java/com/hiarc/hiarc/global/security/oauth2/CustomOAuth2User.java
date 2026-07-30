package com.hiarc.hiarc.global.security.oauth2;

import com.hiarc.hiarc.domain.member.domain.Member;
import lombok.Getter;
import org.springframework.security.oauth2.core.user.DefaultOAuth2User;
import org.springframework.security.oauth2.core.user.OAuth2User;

/** 레거시 OAuth2(userinfo) 로그인 principal. LinearSolve 전환이 끝나는 M2-5 에서 삭제된다. */
@Getter
public class CustomOAuth2User extends DefaultOAuth2User implements MemberPrincipal {

    private final Member member;

    public CustomOAuth2User(OAuth2User oAuth2User, Member member) {
        super(oAuth2User.getAuthorities(), oAuth2User.getAttributes(), "sub");
        this.member = member;
    }
}
