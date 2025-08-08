package com.hiarc.hiarc.domain.recruitment.dto.response;

import com.hiarc.hiarc.domain.semester.domain.SemesterRecruitment;
import java.time.LocalDate;

public record RecruitmentDetailResponse(
        LocalDate startDate,
        LocalDate endDate,
        String generalDescription,
        String militaryDescription,
        String greetingDescription) {

    public static RecruitmentDetailResponse of(SemesterRecruitment recruitment) {
        return new RecruitmentDetailResponse(
                recruitment.getDateRange().getStartDate(),
                recruitment.getDateRange().getEndDate(),
                recruitment.getGeneralDescription(),
                recruitment.getMilitaryDescription(),
                recruitment.getGreetingDescription());
    }
}
