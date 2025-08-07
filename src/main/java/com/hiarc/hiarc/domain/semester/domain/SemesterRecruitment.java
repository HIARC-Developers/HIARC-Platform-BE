package com.hiarc.hiarc.domain.semester.domain;

import com.hiarc.hiarc.domain.common.vo.time.DateTimeRange;
import jakarta.persistence.Embeddable;
import java.time.LocalDateTime;
import lombok.*;

@Getter
@Embeddable
@AllArgsConstructor
@NoArgsConstructor
public class SemesterRecruitment {

    private String generalDescription;

    private String militaryDescription;

    private String greetingDescription;

    private DateTimeRange dateTimeRange;

    public static SemesterRecruitment createEmptyRecruitment() {
        return new SemesterRecruitment("", "", "", new DateTimeRange());
    }

    public boolean isRecruitingNow() {
        return dateTimeRange.contains(LocalDateTime.now());
    }

    public void update(
            DateTimeRange dateTimeRange,
            String generalDescription,
            String militaryDescription,
            String greetingDescription) {
        this.dateTimeRange = dateTimeRange;
        this.generalDescription = generalDescription;
        this.militaryDescription = militaryDescription;
        this.greetingDescription = greetingDescription;
    }

    public void close() {
        this.dateTimeRange = new DateTimeRange(this.dateTimeRange.getStartDateTime(), LocalDateTime.now());
    }
}
