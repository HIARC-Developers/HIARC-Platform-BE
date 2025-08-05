package com.hiarc.hiarc.domain.study.dto.response;

import com.hiarc.hiarc.domain.study.domain.StudyMember;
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

    public static StudyMemberDetailResponse fromEntity(StudyMember studyMember) {
        return StudyMemberDetailResponse.builder()
                .id(studyMember.getMember().getId())
                .name(studyMember.getMember().getName())
                .bojHandle(studyMember.getMember().getBojHandle())
                // 3. 여기서 계산 메소드 호출
                .attendanceCount(studyMember.getAttendance().getPresentCount())
                .assignmentCount(studyMember.getAssignment().getCompletedCount())
                .build();
    }
}
