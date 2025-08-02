package com.hiarc.hiarc.domain.auth.dto.response;

import com.hiarc.hiarc.domain.common.role.AdminRole;
import com.hiarc.hiarc.domain.common.role.MemberRole;
import com.hiarc.hiarc.domain.member.domain.Member;

public record MyInfoResponse(Long memberId, String bojHandle, MemberRole memberRole, AdminRole adminRole) {

    public static MyInfoResponse of(Member member) {
        return new MyInfoResponse(member.getId(), member.getBojHandle(), member.getMemberRole(), member.getAdminRole());
    }
}
