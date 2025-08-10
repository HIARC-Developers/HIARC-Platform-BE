package com.hiarc.hiarc.domain.study.dto.response;

import com.hiarc.hiarc.domain.study.domain.Student;
import com.hiarc.hiarc.domain.study.domain.Study;
import java.util.List;
import lombok.Builder;
import lombok.Getter;

@Getter
@Builder
public class StudentStatusDetailResponse {

    private String studyName;
    private String memberName;
    private String handle; // 유저 핸들(아이디)
    private List<Boolean> attendances;
    private List<Boolean> assignments;
    private Integer totalRounds;

    public static StudentStatusDetailResponse from(Student student, Study study) {
        return StudentStatusDetailResponse.builder()
                .studyName(study.getName())
                .memberName(student.getMember().getName())
                .handle(student.getMember().getBojHandle()) // Member 엔티티에 getHandle() 메소드가 있다고 가정
                .attendances(student.getAttendance().getStatusAsList(study.getTotalRound()))
                .assignments(student.getAssignment().getStatusAsList(study.getTotalRound()))
                .totalRounds(study.getTotalRound())
                .build();
    }
}
