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

    public boolean isBeforeRange() {
        return startDateTime != null && LocalDateTime.now().isBefore(startDateTime);
    }

    public boolean isRangeNow() {
        if (startDateTime == null || endDateTime == null) {
            return false;
        }
        return !LocalDateTime.now().isBefore(startDateTime)
                && !LocalDateTime.now().isAfter(endDateTime);
    }

    public boolean isAfterRange() {
        return endDateTime != null && LocalDateTime.now().isAfter(endDateTime);
    }
}
