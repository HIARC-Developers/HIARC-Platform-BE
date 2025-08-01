package com.hiarc.hiarc.domain.semester.dto.response;

import com.hiarc.hiarc.domain.semester.domain.Semester;

public record SemesterInfoResponse(SemesterSimpleResponse currentSemester, SemesterSimpleResponse recruitingSemester) {

    public static SemesterInfoResponse from(Semester currentSemester) {
        return new SemesterInfoResponse(SemesterSimpleResponse.of(currentSemester), null);
    }

    public static SemesterInfoResponse from(Semester currentSemester, Semester recruitingSemester) {
        return new SemesterInfoResponse(
                SemesterSimpleResponse.of(currentSemester), SemesterSimpleResponse.of(recruitingSemester));
    }
}
