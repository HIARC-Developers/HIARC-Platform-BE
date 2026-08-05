package com.hiarc.hiarc.global.properties;

import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * 가입 폼 임시 저장 정책 값.
 *
 * <p>모집 기간(보통 1~2주)을 넉넉히 덮되 무기한 남지는 않도록 TTL 을 둔다 — draft 는 제출 전 입력값이라 영구 보관 대상이 아니다.
 */
@ConfigurationProperties(prefix = "signup-draft")
public record SignupDraftProperties(long ttlDays) {}
