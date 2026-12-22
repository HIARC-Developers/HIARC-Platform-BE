package com.hiarc.hiarc.domain.member.domain.service;

import com.hiarc.hiarc.domain.common.role.AdminRole;
import com.hiarc.hiarc.domain.common.role.MemberRole;
import com.hiarc.hiarc.domain.common.status.ApplicationStatus;
import com.hiarc.hiarc.global.common.annotation.DomainService;

/** 학기 가입 상태로 회원 등급을 파생하는 순수 함수. 재실행해도 결과가 같아 이벤트 핸들러 멱등성의 근거 */
@DomainService
public class MemberRolePolicy {

    public MemberRole derive(AdminRole adminRole, ApplicationStatus applicationStatus) {
        if (adminRole != null && adminRole != AdminRole.NONE) {
            return MemberRole.ADMIN;
        }
        if (applicationStatus == ApplicationStatus.APPROVED) {
            return MemberRole.REGULAR;
        }
        return MemberRole.ASSOCIATE;
    }
}
