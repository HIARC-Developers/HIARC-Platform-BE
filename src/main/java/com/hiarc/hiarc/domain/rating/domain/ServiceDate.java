package com.hiarc.hiarc.domain.rating.domain;

import java.time.LocalDate;
import java.time.LocalDateTime;

/**
 * 레이팅 서비스 일자. 하루는 06:00 에 바뀌고, 06:00 전은 전날로 친다.
 *
 * <p>06:00 일일 초기화, 스트릭, 시즌 시작일이 이 규칙을 함께 쓴다. 구 {@code Rating} 엔티티에 있던 정적 헬퍼를 본문 그대로 옮겼다.
 */
public final class ServiceDate {

    private ServiceDate() {}

    public static LocalDate current() {
        // 서울 (UTC +09:00) 기준, 06:00 서비스 초기화.
        // 06:00 까지 이전일로 간주.
        return LocalDateTime.now().minusHours(6).toLocalDate();
    }

    public static LocalDate of(LocalDateTime dateTime) {
        // 서울 (UTC +09:00) 기준, 06:00 서비스 초기화.
        // 06:00 까지 이전일로 간주.
        return dateTime.minusHours(6).toLocalDate();
    }
}
