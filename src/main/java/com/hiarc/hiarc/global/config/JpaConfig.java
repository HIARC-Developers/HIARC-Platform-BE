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

        /**
         * 미인증(비동기 리스너·스케줄러 포함)이거나 회원 미조회 시 예외 대신 empty를 반환한다 — 감사자 없이 쓰기가 가능해야
         * 이벤트 핸들러·배치가 엔티티를 저장할 수 있다.
         */
        @Override
        public Optional<Member> getCurrentAuditor() {
            return memberUtil.getCurrentMemberId().flatMap(memberRepository::findById);
        }
    }
}
