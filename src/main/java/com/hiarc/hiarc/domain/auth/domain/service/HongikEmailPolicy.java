package com.hiarc.hiarc.domain.auth.domain.service;

import com.hiarc.hiarc.global.common.annotation.DomainService;
import com.hiarc.hiarc.global.properties.EmailVerificationProperties;
import java.util.List;
import java.util.Locale;

/**
 * 홍익대 이메일 허용 도메인 정책.
 *
 * <p>solved.ac 단체 조회로 하던 소속 검증을 대신하는 축이므로, 판정은 좁고 단순해야 한다 — {@code @} 뒤 문자열이 허용 도메인과 <b>완전히 같을 때만</b>
 * 통과시킨다. 서브도메인 와일드카드나 {@code hongik.ac.kr} 루트 허용은 없다. {@code x.mail.hongik.ac.kr} 처럼 접미사만 맞는 주소, {@code
 * mail.hongik.ac.kr.evil.com} 처럼 접두사만 맞는 주소가 모두 막히는 이유다.
 *
 * <p>무상태 순수 정책 — 리포지토리·애플리케이션 서비스에 의존하지 않고 허용 목록만 주입받는다.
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

    /** 저장·비교의 기준 형태로 정규화한다 (앞뒤 공백 제거 + 소문자화). */
    public String normalize(String email) {
        return email == null ? null : email.trim().toLowerCase(Locale.ROOT);
    }

    public boolean isAllowed(String email) {
        String normalized = normalize(email);
        if (normalized == null || normalized.isEmpty()) {
            return false;
        }

        // '@' 가 없거나 둘 이상이면 도메인을 특정할 수 없다 — 거부한다.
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
