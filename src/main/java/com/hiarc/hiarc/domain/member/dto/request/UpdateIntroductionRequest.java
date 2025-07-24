package com.hiarc.hiarc.domain.member.dto.request;

import lombok.Builder;
import lombok.Getter;

@Getter
@Builder
public class UpdateIntroductionRequest {
    private String introduction;
}
