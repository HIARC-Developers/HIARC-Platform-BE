package com.hiarc.hiarc.global.properties;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.util.StringUtils;

/**
 * 학회 공식 계정 식별 정보.
 *
 * <p>예전에는 이메일 문자열을 코드에 하드코딩해 판정했는데, OIDC 전환 후 로그인 시점의 이메일이 null 이라 그대로 두면 NPE 가 난다. 게다가 그 주소는
 * {@code gmail.com} 이라 홍익대 이메일 인증을 통과할 수 없어 영원히 채워지지 않는다. 그래서 판정 축을 LinearSolve 핸들로 옮기고 값은 외부화한다.
 *
 * <p>핸들 비교는 대소문자를 무시한다(provider 정규화 규칙과 동일).
 */
@ConfigurationProperties(prefix = "hiarc.official-account")
public record OfficialAccountProperties(String linearSolveHandle) {

    public boolean matches(String candidate) {
        return StringUtils.hasText(linearSolveHandle)
                && StringUtils.hasText(candidate)
                && linearSolveHandle.equalsIgnoreCase(candidate);
    }
}
