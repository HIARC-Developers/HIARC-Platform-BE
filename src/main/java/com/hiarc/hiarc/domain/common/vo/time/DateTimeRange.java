package com.hiarc.hiarc.domain.common.vo.time;

import jakarta.persistence.Embeddable;
import java.time.LocalDateTime;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;

@Getter
@Embeddable
@AllArgsConstructor
@NoArgsConstructor
public class DateTimeRange {

    // Todo: DB에서 필드 구별 가능하도록 수정
    private LocalDateTime startDateTime;

    private LocalDateTime endDateTime;

    public boolean contains(LocalDateTime localDateTime) {
        if (startDateTime == null || endDateTime == null) {
            return false;
        }
        return startDateTime.isBefore(localDateTime) && endDateTime.isAfter(localDateTime);
    }
}
