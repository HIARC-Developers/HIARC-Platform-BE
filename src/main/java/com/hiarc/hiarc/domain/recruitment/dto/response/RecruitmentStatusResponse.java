package com.hiarc.hiarc.domain.recruitment.dto.response;

import com.hiarc.hiarc.domain.semester.domain.Semester;
import com.hiarc.hiarc.domain.semester.domain.SemesterType;

public record RecruitmentStatusResponse(boolean isRecruitingNow, Integer semesterYear, SemesterType semesterType) {
    public static RecruitmentStatusResponse of(Semester semester) {
        return new RecruitmentStatusResponse(true, semester.getSemesterYear(), semester.getSemesterType());
    }
}
