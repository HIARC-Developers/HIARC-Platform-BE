package com.hiarc.hiarc.domain.recruitment.dto.response;

import com.hiarc.hiarc.domain.common.status.ActiveStatus;
import com.hiarc.hiarc.domain.common.vo.time.DateRange;
import com.hiarc.hiarc.domain.semester.domain.Semester;
import com.hiarc.hiarc.domain.semester.domain.SemesterRecruitment;
import java.time.LocalDate;

public record AdminRecruitmentDetailResponse(
        Boolean isRecruitmentExist,
        Boolean isApplicationStatusEditable,
        LocalDate startDate,
        LocalDate endDate,
        String generalDescription,
        String militaryDescription,
        String greetingDescription) {

    public static AdminRecruitmentDetailResponse from(Semester semester) {
        SemesterRecruitment recruitment = semester.getRecruitment();
        if (recruitment == null || recruitment.getDateRange() == null) {
            return new AdminRecruitmentDetailResponse(false, false, null, null, null, null, null);
        }

        DateRange dateRange = recruitment.getDateRange();
        if (dateRange.getStartDate() == null || dateRange.getEndDate() == null) {
            return new AdminRecruitmentDetailResponse(false, false, null, null, null, null, null);
        }

        return new AdminRecruitmentDetailResponse(
                true,
                semester.getSemesterStatus() != ActiveStatus.CLOSED, // Closed면 false여야 함
                dateRange.getStartDate(),
                dateRange.getEndDate(),
                recruitment.getGeneralDescription(),
                recruitment.getMilitaryDescription(),
                recruitment.getGreetingDescription());
    }
}
