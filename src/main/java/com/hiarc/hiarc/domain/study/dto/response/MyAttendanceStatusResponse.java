package com.hiarc.hiarc.domain.study.dto.response;

import com.hiarc.hiarc.domain.study.domain.Student;
import java.util.List;

public record MyAttendanceStatusResponse(Integer totalRound, List<Boolean> attendance) {
    public static MyAttendanceStatusResponse of(Student student) {
        return new MyAttendanceStatusResponse(student.getStudy().getTotalRound(), null);
    }
}
