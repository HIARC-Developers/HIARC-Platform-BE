package com.hiarc.hiarc.global.mail;

/**
 * 메일 발송 경계.
 *
 * <p>구현을 인터페이스 뒤로 감춰 두면 SMTP 자격증명 없이도 컨텍스트가 뜨고, 통합 테스트는 {@code @MockitoBean} 으로 실제 발송을 차단할 수 있다(외부 I/O 를
 * 목킹하는 기존 관례와 동일).
 */
public interface MailSender {

    void send(String to, String subject, String body);
}
