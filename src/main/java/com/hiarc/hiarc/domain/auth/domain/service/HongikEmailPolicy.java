package com.hiarc.hiarc.domain.auth.domain.service;

import com.hiarc.hiarc.global.common.annotation.DomainService;
import com.hiarc.hiarc.global.properties.EmailVerificationProperties;
import java.util.List;
import java.util.Locale;

/**
 * 소속 검증을 겸하므로 {@code @} 뒤가 허용 도메인과 완전히 같을 때만 통과. {@code hongik.ac.kr} 루트와
 * {@code x.mail.hongik.ac.kr}(접미사만 일치), {@code mail.hongik.ac.kr.evil.com}(접두사만 일치)은 모두 거부
 */
@DomainService
public class HongikEmailPolicy {

    private final List<String> allowedDomains;

    public HongikEmailPolicy(EmailVerificationProperties properties) {
        this.allowedDomains = properties.allowedDomains() == null
                ? List.of()
                : properties.allowedDomains().stream()
                        .map(domain -> domain.toLowerCase(Locale.ROOT))
                        .toList();
    }

    /** 저장·비교의 기준 형태로 정규화(앞뒤 공백 제거, 소문자화) */
    public String normalize(String email) {
        return email == null ? null : email.trim().toLowerCase(Locale.ROOT);
    }

    public boolean isAllowed(String email) {
        String normalized = normalize(email);
        if (normalized == null || normalized.isEmpty()) {
            return false;
        }

        // '@' 가 없거나 둘 이상이면 도메인을 특정할 수 없어 거부
        int at = normalized.indexOf('@');
        if (at < 0 || at != normalized.lastIndexOf('@')) {
            return false;
        }

        String localPart = normalized.substring(0, at);
        String domain = normalized.substring(at + 1);
        if (localPart.isEmpty()) {
            return false;
        }

        return allowedDomains.contains(domain);
    }
}
