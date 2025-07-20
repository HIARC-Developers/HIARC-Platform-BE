package com.hiarc.hiarc.domain.member.application;

import com.hiarc.hiarc.domain.member.dao.MemberRepository;
import com.hiarc.hiarc.domain.member.domain.Member;
import lombok.RequiredArgsConstructor;
import org.springframework.security.oauth2.core.user.OAuth2User;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class MemberService {

    private final MemberRepository memberRepository;

    @Transactional
    public Member fetchOrCreateFromOAuth(OAuth2User oAuth2User) {
        return memberRepository
                .findByOAuthId(oAuth2User.getName())
                .orElseGet(() -> memberRepository.save(Member.createGuestOf(oAuth2User)));
    }
}
