package com.hiarc.hiarc.domain.study.dto.response;

import com.hiarc.hiarc.domain.study.domain.Student;
import java.util.List;
import lombok.Builder;
import lombok.Getter;

@Getter
@Builder
public class StudentStatusSimpleResponse {

    private Long memberId;
    private String memberName;
    private String bojHandle;
    private List<Boolean> attendances;
    private Integer attendanceCount;
    private List<Boolean> assignments;
    private Integer assignmentCount;
    private Integer totalRounds;

    public static StudentStatusSimpleResponse from(Student student, int totalRound) {
        return StudentStatusSimpleResponse.builder()
                .memberId(student.getMember().getId())
                .memberName(student.getMember().getName())
                .bojHandle(student.getMember().getBojHandle())
                .attendances(student.getAttendance().getStatusAsList(totalRound))
                .attendanceCount(student.getAttendance().getActiveCount())
                .assignments(student.getAssignment().getStatusAsList(totalRound))
                .assignmentCount(student.getAssignment().getActiveCount())
                .totalRounds(totalRound)
                .build();
    }
}
