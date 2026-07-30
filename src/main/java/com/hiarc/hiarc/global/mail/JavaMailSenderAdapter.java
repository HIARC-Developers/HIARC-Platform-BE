package com.hiarc.hiarc.global.mail;

import com.hiarc.hiarc.global.common.apiPayload.code.status.ErrorStatus;
import com.hiarc.hiarc.global.common.exception.GeneralException;
import com.hiarc.hiarc.global.properties.EmailVerificationProperties;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.mail.MailException;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;

/**
 * 스프링 {@link JavaMailSender} 기반 구현.
 *
 * <p>발송은 <b>동기</b>다 — 비동기로 돌리면 코드는 Redis 에 남았는데 메일은 오지 않은 상태가 조용히 묻힌다. 대신 SMTP connection/read/write
 * 타임아웃을 5초로 묶어 요청 스레드가 오래 잡히지 않게 한다(application-mail.yml).
 *
 * <p>모든 발송 실패는 {@code EMAIL_SEND_FAILED} 로 감싸 사용자에게 그대로 드러낸다.
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class JavaMailSenderAdapter implements MailSender {

    private final JavaMailSender javaMailSender;
    private final EmailVerificationProperties properties;

    @Override
    public void send(String to, String subject, String body) {
        SimpleMailMessage message = new SimpleMailMessage();
        message.setTo(to);
        message.setSubject(subject);
        message.setText(body);
        if (StringUtils.hasText(properties.from())) {
            message.setFrom(properties.from());
        }

        try {
            javaMailSender.send(message);
        } catch (MailException e) {
            // 주소 자체를 로그에 남기지 않는다 — 실패 원인 파악에는 예외 메시지로 충분하다.
            log.error("인증 메일 발송 실패: {}", e.getMessage());
            throw new GeneralException(ErrorStatus.EMAIL_SEND_FAILED);
        }
    }
}
