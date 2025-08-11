package com.hiarc.hiarc.domain.study.dto.response;

import com.hiarc.hiarc.domain.study.domain.Student;
import com.hiarc.hiarc.domain.study.domain.Study;
import java.util.List;

public record StudentStatusDetailResponse(
        String studyName,
        String memberName,
        String handle, // 유저 핸들(아이디)
        List<Boolean> attendances,
        List<Boolean> assignments,
        Integer totalRounds) {

    public static StudentStatusDetailResponse from(Student student, Study study) {
        return new StudentStatusDetailResponse(
                study.getName(),
                student.getMember().getName(),
                student.getMember().getBojHandle(), // Member 엔티티에 getHandle() 메소드가 있다고 가정
                student.getAttendance().getStatusAsList(study.getTotalRound()),
                student.getAssignment().getStatusAsList(study.getTotalRound()),
                study.getTotalRound());
    }
}
