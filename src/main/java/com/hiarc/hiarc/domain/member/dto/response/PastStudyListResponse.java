package com.hiarc.hiarc.domain.member.dto.response;

import com.hiarc.hiarc.domain.semester.domain.Semester;
import com.hiarc.hiarc.domain.study.domain.vo.WeeklyStatus;
import lombok.Builder;
import lombok.Getter;

@Getter
@Builder
public class PastStudyListResponse {
    private Semester semester;
    private String studyName;
    private WeeklyStatus attendance;
    private WeeklyStatus assignment;
}
