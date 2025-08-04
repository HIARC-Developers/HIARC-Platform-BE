package com.hiarc.hiarc.domain.study.dto.response;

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
}
