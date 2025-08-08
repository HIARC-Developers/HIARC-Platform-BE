package com.hiarc.hiarc.domain.semester.domain;

import com.hiarc.hiarc.domain.common.vo.time.DateRange;
import jakarta.persistence.Embeddable;
import java.time.LocalDate;
import lombok.*;

@Getter
@Embeddable
@AllArgsConstructor
@NoArgsConstructor
public class SemesterRecruitment {

    private String generalDescription;

    private String militaryDescription;

    private String greetingDescription;

    private DateRange dateRange;

    public static SemesterRecruitment createEmptyRecruitment() {
        return new SemesterRecruitment("", "", "", new DateRange());
    }

    public boolean isRecruitingNow() {
        return dateRange.contains(LocalDate.now());
    }

    public void update(
            DateRange dateRange, String generalDescription, String militaryDescription, String greetingDescription) {
        this.dateRange = dateRange;
        this.generalDescription = generalDescription;
        this.militaryDescription = militaryDescription;
        this.greetingDescription = greetingDescription;
    }
}
