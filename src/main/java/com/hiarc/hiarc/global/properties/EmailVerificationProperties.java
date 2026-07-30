package com.hiarc.hiarc.global.properties;

import java.util.List;
import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * 홍익대 이메일 인증 정책 값.
 *
 * <p>코드 TTL·재발송 쿨다운·시도 상한·일일 발송 상한은 무차별 대입 방어 4중 장치이며, {@code allowedDomains} 는 완전 일치 비교 대상이다(서브도메인 허용 없음).
 */
@ConfigurationProperties(prefix = "email-verification")
public record EmailVerificationProperties(
        long codeTtlSeconds,
        long cooldownSeconds,
        int maxAttempts,
        int dailyLimit,
        String from,
        List<String> allowedDomains) {}
