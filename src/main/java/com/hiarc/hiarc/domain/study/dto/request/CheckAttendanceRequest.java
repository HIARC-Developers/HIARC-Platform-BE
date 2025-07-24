package com.hiarc.hiarc.domain.study.dto.request;

import lombok.Builder;
import lombok.Getter;

@Getter
@Builder
public class CheckAttendanceRequest {
    private Long memberId;
    private Integer week;
    private Boolean status;
}
