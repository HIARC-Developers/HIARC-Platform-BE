package com.hiarc.hiarc.domain.study.dto.response;

import com.hiarc.hiarc.domain.study.domain.StudyMember;
import java.util.List;

public record MyAttendanceStatusResponse(Integer totalRound, List<Boolean> attendance) {
    public static MyAttendanceStatusResponse of(StudyMember studyMember) {
        return new MyAttendanceStatusResponse(
                studyMember.getStudy().getTotalRound(),
                studyMember.getAttendance().getRawAttendanceData());
    }
}
