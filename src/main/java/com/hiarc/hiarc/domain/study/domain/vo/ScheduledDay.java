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

    // get 으로 시작하는 이름 때문에 리스트를 반환하는 이 메서드를 JPA 매핑 프로퍼티로 인식하는 오류 방지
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

    public static ScheduledDay from(List<DayOfWeek> daysOfWeek) {
        int rawScheduledDayData = 0;
        for (DayOfWeek dayOfWeek : new java.util.HashSet<>(daysOfWeek)) {
            rawScheduledDayData = rawScheduledDayData | 1 << dayOfWeek.getValue();
        }
        return new ScheduledDay(rawScheduledDayData);
    }
}
