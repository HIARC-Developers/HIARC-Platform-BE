package com.hiarc.hiarc.domain.recruitment.dto.response;

import com.hiarc.hiarc.domain.semester.domain.Semester;

public record RecruitmentStatusResponse(boolean isRecruitingNow, Integer semesterYear, String semesterType) {
    public static RecruitmentStatusResponse of(Semester semester) {
        return new RecruitmentStatusResponse(
                true, semester.getSemesterYear(), semester.getSemesterType().getValue());
    }
}
