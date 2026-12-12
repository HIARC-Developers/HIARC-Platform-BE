package com.hiarc.hiarc.domain.study.dto.response;

import com.hiarc.hiarc.domain.member.domain.MemberV3;

public record StudentListResponse(Long id, String name, String email) {

    public static StudentListResponse of(MemberV3 member) {
        return new StudentListResponse(member.getId(), member.getName(), member.getEmail());
    }
}
