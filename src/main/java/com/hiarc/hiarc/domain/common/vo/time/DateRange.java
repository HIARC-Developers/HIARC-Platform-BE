package com.hiarc.hiarc.domain.common.vo.time;

import jakarta.persistence.Embeddable;
import java.time.LocalDate;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;

@Getter
@Embeddable
@NoArgsConstructor
@AllArgsConstructor
public class DateRange {

    private LocalDate startDate;

    private LocalDate endDate;

    public boolean isBeforeRange() {
        return startDate != null && LocalDate.now().isBefore(startDate);
    }

    public boolean isRangeNow() {
        if (startDate == null || endDate == null) {
            return false;
        }
        return !LocalDate.now().isBefore(startDate) && !LocalDate.now().isAfter(endDate);
    }

    public boolean isAfterRange() {
        return endDate != null && LocalDate.now().isAfter(endDate);
    }
}
