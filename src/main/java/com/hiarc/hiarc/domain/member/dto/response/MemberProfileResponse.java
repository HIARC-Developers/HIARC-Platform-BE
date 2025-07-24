package com.hiarc.hiarc.domain.member.dto.response;

import com.hiarc.hiarc.domain.rating.domain.Division;
import com.hiarc.hiarc.domain.rating.domain.Tier;
import lombok.Builder;
import lombok.Getter;

@Getter
@Builder
public class MemberProfileResponse {
    private String bojHandle;
    private String name;
    private Division division;
    private Tier tier;
    private String introduction;
}
