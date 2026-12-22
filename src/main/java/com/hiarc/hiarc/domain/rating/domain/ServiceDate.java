package com.hiarc.hiarc.domain.rating.domain;

import java.time.LocalDate;
import java.time.LocalDateTime;

/** 레이팅 서비스 일자. 06:00 에 하루가 바뀌고 06:00 전은 전날로 계산. 일일 초기화·스트릭·시즌 시작일의 공통 규칙 */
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
