package com.hiarc.hiarc.domain.auth.dto.response;

import com.hiarc.hiarc.domain.auth.dto.ApprovedNotificationDto;
import com.hiarc.hiarc.domain.common.role.AdminRole;
import com.hiarc.hiarc.domain.common.role.MemberRole;
import com.hiarc.hiarc.domain.member.domain.Member;
import com.hiarc.hiarc.domain.semester.domain.SemesterMember;

public record MyInfoResponse(
        Long memberId,
        String bojHandle,
        MemberRole memberRole,
        AdminRole adminRole,
        ApprovedNotificationDto approvedNotification) {

    public static MyInfoResponse of(Member member, SemesterMember semesterMember) {

        if (semesterMember != null
                && semesterMember.getHasApprovedNotification() != null
                && semesterMember.getHasApprovedNotification()) {
            return new MyInfoResponse(
                    member.getId(),
                    member.getBojHandle(),
                    member.getMemberRole(),
                    member.getAdminRole(),
                    ApprovedNotificationDto.from(semesterMember.getSemester()));
        }

        return new MyInfoResponse(
                member.getId(), member.getBojHandle(), member.getMemberRole(), member.getAdminRole(), null);
    }
}
