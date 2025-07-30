package com.hiarc.hiarc.domain.member.dto;

import lombok.Builder;
import lombok.Data;

@Data
@Builder
public class MemberDto {
    private String name;
    private String bojHandle;
    private String studentId;
    private String phoneAddress;
    private String email;
    private String department;
}
