package com.hiarc.hiarc.domain.semester.domain;

import com.hiarc.hiarc.domain.common.vo.time.DateRange;
import jakarta.persistence.Embeddable;
import java.time.LocalDate;
import lombok.*;

@Getter
@Embeddable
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
        return dateRange != null && dateRange.contains(LocalDate.now());
    }

    public void update(
            DateRange dateRange, String generalDescription, String militaryDescription, String greetingDescription) {
        this.dateRange = dateRange != null ? dateRange : new DateRange();
        this.generalDescription = generalDescription;
        this.militaryDescription = militaryDescription;
        this.greetingDescription = greetingDescription;
    }

    @Builder(access = AccessLevel.PRIVATE)
    private SemesterRecruitment(
            String generalDescription, String militaryDescription, String greetingDescription, DateRange dateRange) {
        this.generalDescription = generalDescription;
        this.militaryDescription = militaryDescription;
        this.greetingDescription = greetingDescription;
        this.dateRange = dateRange;
    }

    public static SemesterRecruitment createEmptySemesterRecruitment() {
        return SemesterRecruitment.builder()
                .generalDescription("")
                .militaryDescription("")
                .greetingDescription("")
                .dateRange(new DateRange())
                .build();
    }

    public static SemesterRecruitment createSemesterRecruitment(SemesterRecruitment prev) {
        return SemesterRecruitment.builder()
                .generalDescription(prev.getGeneralDescription())
                .militaryDescription(prev.getMilitaryDescription())
                .greetingDescription(prev.getGreetingDescription())
                .dateRange(new DateRange())
                .build();
    }

    public static SemesterRecruitment createSemesterRecruitment(
            String generalDescription, String militaryDescription, String greetingDescription, DateRange dateRange) {
        return SemesterRecruitment.builder()
                .generalDescription(generalDescription)
                .militaryDescription(militaryDescription)
                .greetingDescription(greetingDescription)
                .dateRange(dateRange)
                .build();
    }
}
