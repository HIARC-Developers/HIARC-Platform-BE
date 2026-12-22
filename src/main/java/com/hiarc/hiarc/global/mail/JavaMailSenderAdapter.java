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
 * 비동기면 코드는 Redis 에 남았는데 메일은 오지 않은 상태가 조용히 묻히므로 동기 발송.
 * SMTP 타임아웃 5초(application-mail.yml)로 요청 스레드 점유를 제한하고, 실패는 {@code EMAIL_SEND_FAILED} 로 노출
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
            // 주소 자체는 로그에 남기지 않음. 실패 원인 파악에는 예외 메시지로 충분
            log.error("인증 메일 발송 실패: {}", e.getMessage());
            throw new GeneralException(ErrorStatus.EMAIL_SEND_FAILED);
        }
    }
}
