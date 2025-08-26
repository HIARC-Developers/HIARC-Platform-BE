package com.hiarc.hiarc.domain.semester.dto.response;

import com.hiarc.hiarc.domain.semester.domain.Semester;
import com.hiarc.hiarc.domain.semester.domain.SemesterType;

public record SemesterSimpleResponse(Long semesterId, Integer semesterYear, SemesterType semesterType) {

    public static SemesterSimpleResponse of(Semester semester) {
        return new SemesterSimpleResponse(semester.getId(), semester.getSemesterYear(), semester.getSemesterType());
    }
}
