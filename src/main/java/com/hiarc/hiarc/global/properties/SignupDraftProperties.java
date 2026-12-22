package com.hiarc.hiarc.global.properties;

import org.springframework.boot.context.properties.ConfigurationProperties;

/** draft 는 제출 전 입력값이라 영구 보관하지 않음. TTL 은 모집 기간(보통 1~2주)을 넉넉히 덮는 길이로 설정 */
@ConfigurationProperties(prefix = "signup-draft")
public record SignupDraftProperties(long ttlDays) {}
