package com.hiarc.hiarc.global.config;

import com.hiarc.hiarc.domain.member.dao.MemberRepository;
import com.hiarc.hiarc.domain.member.domain.Member;
import com.hiarc.hiarc.global.common.apiPayload.code.status.ErrorStatus;
import com.hiarc.hiarc.global.common.exception.GeneralException;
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
            Long currentMemberId = memberUtil
                    .getCurrentMemberId()
                    .orElseThrow(() -> new GeneralException(ErrorStatus.MEMBER_NOT_FOUND));
            return Optional.of(memberRepository
                    .findById(currentMemberId)
                    .orElseThrow(() -> new GeneralException(ErrorStatus.MEMBER_NOT_FOUND)));
        }
    }
}
