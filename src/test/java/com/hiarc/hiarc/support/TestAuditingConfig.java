package com.hiarc.hiarc.support;

import com.hiarc.hiarc.domain.member.domain.MemberV3;
import java.util.Optional;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.data.domain.AuditorAware;
import org.springframework.data.jpa.repository.config.EnableJpaAuditing;

/**
 * BaseEntity(감사 필드)를 영속화하는 {@code @DataJpaTest}에서 사용하는 감사 설정.
 *
 * <p>운영 {@code AuditorAwareImpl}은 인증된 회원이 없으면 MEMBER_NOT_FOUND 예외를 던진다. 전체 테스트 스위트를 한 JVM에서 돌릴 때 감사 핸들러가
 * 공유되어 {@code @DataJpaTest}에서도 이 예외가 발생하므로, 감사자를 비우는(no-op) AuditorAware를 이 컨텍스트에 등록해 회피한다.
 */
@TestConfiguration
@EnableJpaAuditing(auditorAwareRef = "testAuditorAware")
public class TestAuditingConfig {

    @Bean
    public AuditorAware<MemberV3> testAuditorAware() {
        return Optional::empty;
    }
}
