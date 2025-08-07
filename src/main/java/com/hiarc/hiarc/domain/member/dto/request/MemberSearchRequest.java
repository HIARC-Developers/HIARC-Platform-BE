package com.hiarc.hiarc.domain.member.dto.request;

import com.hiarc.hiarc.domain.member.domain.AbsenceStatus;
import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
public class MemberSearchRequest {
    private String name;
    private String bojHandle;
    private Long semester;
    private AbsenceStatus absenceStatus;
}
