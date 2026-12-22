package com.hiarc.hiarc.global.config;

import com.hiarc.hiarc.domain.member.dao.MemberV3Repository;
import com.hiarc.hiarc.domain.member.domain.MemberV3;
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
    public static class AuditorAwareImpl implements AuditorAware<MemberV3> {

        private final MemberUtil memberUtil;
        private final MemberV3Repository memberV3Repository;

        /**
         * 미인증(비동기 리스너·스케줄러 포함)이거나 회원이 조회되지 않으면 예외 대신 empty 반환.
         * 감사자 없이도 이벤트 핸들러·배치가 엔티티를 저장할 수 있어야 하기 때문
         */
        @Override
        public Optional<MemberV3> getCurrentAuditor() {
            return memberUtil.getCurrentMemberId().flatMap(memberV3Repository::findById);
        }
    }
}
