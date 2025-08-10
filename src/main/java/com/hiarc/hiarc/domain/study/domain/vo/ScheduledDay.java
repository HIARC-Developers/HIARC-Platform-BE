package com.hiarc.hiarc.domain.study.domain.vo;

import jakarta.persistence.Embeddable;
import java.time.DayOfWeek;
import java.time.LocalDate;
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

    private int rawScheduledDayData;

    public List<String> getDaysOfWeek() {
        final List<String> days = new ArrayList<>();
        final String[] dayNames = {"일요일", "월요일", "화요일", "수요일", "목요일", "금요일", "토요일"};

        for (int i = 0; i < 7; i++) {
            // 1을 i번 왼쪽으로 시프트하여 마스크를 생성 (예: 0000001, 0000010, ...)
            int mask = 1 << i;
            // rawScheduledDayData와 마스크의 비트 AND 연산 결과가 0이 아니면 해당 요일이 선택된 것
            if ((rawScheduledDayData & mask) != 0) {
                days.add(dayNames[i]);
            }
        }

        return days;
    }

    public boolean isScheduled(DayOfWeek dayOfWeek) {
        // DayOfWeek enum 값(월요일=1, ..., 일요일=7)을 비트 위치(일요일=0, ..., 토요일=6)로 변환
        int bitPosition = dayOfWeek.getValue() % 7;

        // 해당 위치의 비트가 1인지 확인하기 위한 마스크 생성
        int mask = 1 << bitPosition;

        // 비트 AND 연산으로 해당 요일이 포함되었는지 확인
        return (rawScheduledDayData & mask) != 0;
    }

    public boolean isScheduledToday() {
        DayOfWeek today = LocalDate.now().getDayOfWeek();
        return isScheduled(today);
    }
}
