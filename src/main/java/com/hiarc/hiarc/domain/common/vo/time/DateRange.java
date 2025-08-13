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

    public boolean contains(LocalDate localDate) {
        if (startDate == null || endDate == null) {
            return false;
        }
        return !localDate.isBefore(startDate) && !localDate.isAfter(endDate);
    }
}
