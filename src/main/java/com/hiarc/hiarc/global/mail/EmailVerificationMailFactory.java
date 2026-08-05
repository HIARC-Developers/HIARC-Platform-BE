package com.hiarc.hiarc.global.mail;

import com.hiarc.hiarc.global.properties.EmailVerificationProperties;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

/**
 * 인증 메일의 제목·본문을 만든다.
 *
 * <p>템플릿 엔진(mustache/thymeleaf)을 새로 들이지 않는다 — 메일 한 종류를 위해 의존성을 늘릴 이유가 없어 텍스트 블록으로 충분하다.
 */
@Component
@RequiredArgsConstructor
public class EmailVerificationMailFactory {

    private static final String SUBJECT = "[HI-ARC] 이메일 인증 코드";

    private final EmailVerificationProperties properties;

    public String subject() {
        return SUBJECT;
    }

    public String body(String code) {
        long minutes = Math.max(1, properties.codeTtlSeconds() / 60);
        return """
                안녕하세요, HI-ARC 입니다.

                아래 인증 코드를 입력해 이메일 인증을 완료해 주세요.

                    %s

                이 코드는 %d분 후 만료됩니다.
                본인이 요청하지 않았다면 이 메일을 무시하셔도 됩니다.
                """
                .formatted(code, minutes);
    }
}
