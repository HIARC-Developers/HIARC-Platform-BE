package com.hiarc.hiarc.domain.study.dto.request;

import lombok.Getter;

@Getter
public class CheckAttendanceRequest {
    private Long memberId;
    private Integer week;
    private Boolean status;
}
