package com.hiarc.hiarc.domain.announcement.domain;

import com.hiarc.hiarc.domain.common.vo.time.DateRange;
import jakarta.persistence.Embeddable;
import jakarta.persistence.Embedded;
import java.time.LocalDate;
import lombok.AccessLevel;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;

@Getter
@Embeddable
@NoArgsConstructor(access = AccessLevel.PROTECTED)
@AllArgsConstructor(access = AccessLevel.PRIVATE)
public class ApplicationForm {

    private String applicationUrl;

    @Embedded
    private DateRange dateRange;

    public static ApplicationForm from(String applicationUrl, LocalDate startDate, LocalDate endDate) {
        return new ApplicationForm(applicationUrl, new DateRange(startDate, endDate));
    }
}
