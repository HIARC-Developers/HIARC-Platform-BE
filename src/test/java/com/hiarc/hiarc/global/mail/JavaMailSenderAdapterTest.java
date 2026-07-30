package com.hiarc.hiarc.global.mail;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.BDDMockito.willThrow;
import static org.mockito.Mockito.verify;

import com.hiarc.hiarc.global.common.apiPayload.code.status.ErrorStatus;
import com.hiarc.hiarc.global.common.exception.GeneralException;
import com.hiarc.hiarc.global.properties.EmailVerificationProperties;
import java.util.List;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.mail.MailSendException;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;

/**
 * {@link JavaMailSenderAdapter} 단위 테스트.
 *
 * <p>SMTP 에 실제로 붙지 않는다 — {@link JavaMailSender} 를 목킹해 메시지 조립과 실패 변환만 본다.
 */
@ExtendWith(MockitoExtension.class)
class JavaMailSenderAdapterTest {

    @Mock
    private JavaMailSender javaMailSender;

    private JavaMailSenderAdapter adapterWithFrom(String from) {
        return new JavaMailSenderAdapter(
                javaMailSender, new EmailVerificationProperties(300L, 60L, 5, 10, from, List.of("mail.hongik.ac.kr")));
    }

    @Test
    @DisplayName("수신자·제목·본문·발신자를 담아 발송한다")
    void sendsMessage() {
        adapterWithFrom("no-reply@hiarc.test").send("hong@mail.hongik.ac.kr", "제목", "본문");

        ArgumentCaptor<SimpleMailMessage> captor = ArgumentCaptor.forClass(SimpleMailMessage.class);
        verify(javaMailSender).send(captor.capture());
        SimpleMailMessage sent = captor.getValue();
        assertThat(sent.getTo()).containsExactly("hong@mail.hongik.ac.kr");
        assertThat(sent.getSubject()).isEqualTo("제목");
        assertThat(sent.getText()).isEqualTo("본문");
        assertThat(sent.getFrom()).isEqualTo("no-reply@hiarc.test");
    }

    @Test
    @DisplayName("from 이 비어 있으면 설정하지 않는다 (SMTP 기본 발신자 사용)")
    void omitsBlankFrom() {
        adapterWithFrom("").send("hong@mail.hongik.ac.kr", "제목", "본문");

        ArgumentCaptor<SimpleMailMessage> captor = ArgumentCaptor.forClass(SimpleMailMessage.class);
        verify(javaMailSender).send(captor.capture());
        assertThat(captor.getValue().getFrom()).isNull();
    }

    @Test
    @DisplayName("발송 실패는 EMAIL_SEND_FAILED 로 감싼다")
    void wrapsFailure() {
        willThrow(new MailSendException("smtp down")).given(javaMailSender).send(any(SimpleMailMessage.class));

        assertThatThrownBy(() -> adapterWithFrom("no-reply@hiarc.test").send("hong@mail.hongik.ac.kr", "제목", "본문"))
                .isInstanceOf(GeneralException.class)
                .extracting(e -> ((GeneralException) e).getCode())
                .isEqualTo(ErrorStatus.EMAIL_SEND_FAILED);
    }

    @Test
    @DisplayName("정상 발송이면 예외를 던지지 않는다")
    void succeedsQuietly() {
        assertThatCode(() -> adapterWithFrom("no-reply@hiarc.test").send("hong@mail.hongik.ac.kr", "제목", "본문"))
                .doesNotThrowAnyException();
    }
}
