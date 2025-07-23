package com.hiarc.hiarc.domain.member.dto.response;

import lombok.Builder;
import lombok.Getter;

@Getter
@Builder
public class MemberProfileResponse {
    private String bojHandle;
    private String email;
    private String introduction;
}
