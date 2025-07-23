package com.hiarc.hiarc.domain.member.dto.response;

import com.hiarc.hiarc.domain.study.domain.vo.Assignment;
import com.hiarc.hiarc.domain.study.domain.vo.Attendance;
import lombok.Builder;
import lombok.Getter;

@Getter
@Builder
public class CurrentStudyParticipantResponse {
    private String studyName;
    private Attendance attendance;
    private Assignment assignment;
}
