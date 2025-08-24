package com.hiarc.hiarc.domain.study.domain.vo;

import jakarta.persistence.Embeddable;
import jakarta.persistence.Transient;
import java.time.DayOfWeek;
import java.util.ArrayList;
import java.util.List;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;

@Getter
@Embeddable
@AllArgsConstructor
@NoArgsConstructor
public class ScheduledDay {

    private int rawScheduledDayData = 0;

    // 처음보는 오류 메시지.. get... 네이밍 때문에 반환형이 리스트인 이 메서드를 JPA 매핑하는 프로퍼티로 인식함
    @Transient
    public List<DayOfWeek> getDaysOfWeek() {
        List<DayOfWeek> daysOfWeek = new ArrayList<>();

        for (int i = 1; i <= 7; i++) {
            if ((rawScheduledDayData & (1 << i)) != 0) {
                daysOfWeek.add(DayOfWeek.of(i));
            }
        }

        return daysOfWeek;
    }

    public boolean isScheduledAt(DayOfWeek dayOfWeek) {
        return (rawScheduledDayData & (1 << dayOfWeek.getValue())) != 0;
    }

    public static ScheduledDay from(List<DayOfWeek> daysOfWeek) {
        int rawScheduledDayData = 0;
        for (DayOfWeek dayOfWeek : new java.util.HashSet<>(daysOfWeek)) {
            rawScheduledDayData = rawScheduledDayData | 1 << dayOfWeek.getValue();
        }
        return new ScheduledDay(rawScheduledDayData);
    }
}
