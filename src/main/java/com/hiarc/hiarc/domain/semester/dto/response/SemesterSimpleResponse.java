package com.hiarc.hiarc.domain.semester.dto.response;

import com.hiarc.hiarc.domain.semester.domain.Semester;

public record SemesterSimpleResponse(Long semesterId, Integer semesterYear, String semesterType) {

    public static SemesterSimpleResponse of(Semester semester) {
        return new SemesterSimpleResponse(
                semester.getId(),
                semester.getSemesterYear(),
                semester.getSemesterType().getValue());
    }
}
