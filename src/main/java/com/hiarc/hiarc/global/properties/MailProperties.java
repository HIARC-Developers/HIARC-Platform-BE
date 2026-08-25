package com.hiarc.hiarc.global.properties;

import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * SMTP 접속 정보.
 *
 * <p>Spring Boot 자동설정(MailSenderPropertiesConfiguration)이 동일 prefix 를 자체 클래스로 바인딩해 {@code JavaMailSender} 를 만들고,
 * 이 record 는 애플리케이션 코드가 설정 주입 여부를 타입 안전하게 확인하기 위한 읽기 전용 뷰다. 같은 prefix 에 대한 중복 바인딩은 클래스 단위로 이루어지므로 충돌하지 않는다.
 */
@ConfigurationProperties(prefix = "spring.mail")
public record MailProperties(String host, Integer port, String username, String password) {}
