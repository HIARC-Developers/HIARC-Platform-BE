package com.hiarc.hiarc.global.security.oauth2;

import com.hiarc.hiarc.domain.member.application.MemberService;
import com.hiarc.hiarc.domain.member.domain.Member;
import lombok.RequiredArgsConstructor;
import org.springframework.security.oauth2.client.userinfo.DefaultOAuth2UserService;
import org.springframework.security.oauth2.client.userinfo.OAuth2UserRequest;
import org.springframework.security.oauth2.core.OAuth2AuthenticationException;
import org.springframework.security.oauth2.core.user.OAuth2User;
import org.springframework.stereotype.Service;

/**
 * 레거시 OAuth2(userinfo) 유저 서비스. Google registration 과 함께 M2-5 에서 삭제된다.
 *
 * <p>회원 확정 로직은 {@code fetchOrCreateFromOidc} 하나로 합쳤다. 이 경로에는 handle 클레임이 없어 null 을 넘기며, 그 경우 §3.3 의 핸들 기반
 * 분기는 건너뛰고 sub 조회/신규 생성만 이루어진다.
 */
@Service
@RequiredArgsConstructor
public class CustomOAuth2UserService extends DefaultOAuth2UserService {

    private final MemberService memberService;

    @Override
    public OAuth2User loadUser(OAuth2UserRequest userRequest) throws OAuth2AuthenticationException {
        OAuth2User oAuth2User = super.loadUser(userRequest);
        Member member = memberService.fetchOrCreateFromOidc(new OidcMemberInfo(oAuth2User.getName(), null));
        return new CustomOAuth2User(oAuth2User, member);
    }
}
