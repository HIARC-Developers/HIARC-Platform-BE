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

    private LocalDateTime startDateTime;

    private LocalDateTime endDateTime;

    public boolean isInRange(LocalDateTime localDateTime) {
        return startDateTime.isBefore(localDateTime) && endDateTime.isAfter(localDateTime);
    }
}
