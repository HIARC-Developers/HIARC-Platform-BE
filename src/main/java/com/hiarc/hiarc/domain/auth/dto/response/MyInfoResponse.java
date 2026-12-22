package com.hiarc.hiarc.domain.auth.dto.response;

import com.hiarc.hiarc.domain.auth.dto.ApprovedNotificationDto;
import com.hiarc.hiarc.domain.common.role.AdminRole;
import com.hiarc.hiarc.domain.common.role.MemberRole;
import com.hiarc.hiarc.domain.member.domain.MemberV3;
import com.hiarc.hiarc.domain.semester.domain.SemesterMemberV3;

/**
 * {@code needEmailVerification}·{@code isSignupCompleted}·{@code hasSignupDraft} 는 가입 단계 판정용.
 * OAuth 콜백 쿼리는 한 번뿐이라, AT 쿠키만 들고 SPA 에 재진입한 사용자가 이어서 작성하려면 필요
 */
public record MyInfoResponse(
        Long memberId,
        String handle,
        MemberRole memberRole,
        AdminRole adminRole,
        boolean needEmailVerification,
        boolean isSignupCompleted,
        boolean hasSignupDraft,
        ApprovedNotificationDto approvedNotification) {

    /** @param notificationTarget 현재 학기가 아닌 모집 중 학기의 행일 수 있어 알림 판정에만 사용. 등급·역할은 {@code member} 기준 */
    public static MyInfoResponse of(MemberV3 member, SemesterMemberV3 notificationTarget, boolean hasSignupDraft) {

        boolean showApprovedNotification = notificationTarget != null
                && notificationTarget.getHasApprovedNotification() != null
                && notificationTarget.getHasApprovedNotification();

        return new MyInfoResponse(
                member.getId(),
                member.getHandle(),
                member.getMemberRole(),
                member.getAdminRole(),
                member.getEmailVerifiedAt() == null,
                Boolean.TRUE.equals(member.getIsSignupCompleted()),
                hasSignupDraft,
                showApprovedNotification ? ApprovedNotificationDto.from(notificationTarget.getSemester()) : null);
    }
}
