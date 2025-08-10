package com.hiarc.hiarc.global.config;

import com.hiarc.hiarc.domain.member.dao.MemberRepository;
import com.hiarc.hiarc.domain.member.domain.Member;
import com.hiarc.hiarc.global.util.MemberUtil;
import java.util.Optional;
import lombok.RequiredArgsConstructor;
import org.springframework.context.annotation.Configuration;
import org.springframework.data.domain.AuditorAware;
import org.springframework.data.jpa.repository.config.EnableJpaAuditing;
import org.springframework.stereotype.Component;

@Configuration
@EnableJpaAuditing
public class JpaConfig {

    @Component
    @RequiredArgsConstructor
    public static class AuditorAwareImpl implements AuditorAware<Member> {

        private final MemberUtil memberUtil;
        private final MemberRepository memberRepository;

        @Override
        public Optional<Member> getCurrentAuditor() {
            Long currentMemberId =
                    memberUtil.getCurrentMemberId().orElseThrow(() -> new RuntimeException("존재하지 않는 회원입니다."));
            return Optional.of(memberRepository
                    .findById(currentMemberId)
                    .orElseThrow(() -> new RuntimeException("Member not found")));
        }
    }
}
