package com.hiarc.hiarc.domain.study.dto.request;

import lombok.Builder;
import lombok.Getter;

@Getter
@Builder
public class CreateStudyNoticeRequest {
    private String title;
    private String content;
}
