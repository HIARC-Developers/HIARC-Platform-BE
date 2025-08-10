package com.hiarc.hiarc.domain.study.dto.response;

import com.hiarc.hiarc.domain.study.domain.Student;
import lombok.Builder;
import lombok.Getter;

@Getter
@Builder
public class StudyMemberDetailResponse {
    private Long id;
    private String name;
    private String bojHandle;
    private Integer attendanceCount;
    private Integer assignmentCount;

    public static StudyMemberDetailResponse fromEntity(Student student) {
        return StudyMemberDetailResponse.builder()
                .id(student.getMember().getId())
                .name(student.getMember().getName())
                .bojHandle(student.getMember().getBojHandle())
                // 3. 여기서 계산 메소드 호출
                .attendanceCount(student.getAttendance().getActiveCount())
                .assignmentCount(student.getAssignment().getActiveCount())
                .build();
    }
}
