package com.hiarc.hiarc.domain.auth.dto.response;

import com.hiarc.hiarc.domain.auth.dto.ApprovedNotificationDto;
import com.hiarc.hiarc.domain.common.role.AdminRole;
import com.hiarc.hiarc.domain.common.role.MemberRole;
import com.hiarc.hiarc.domain.member.domain.Member;
import com.hiarc.hiarc.domain.semester.domain.SemesterMember;

/**
 * 로그인한 사용자의 렌더링용 정보.
 *
 * <p>{@code needEmailVerification}·{@code isSignupCompleted}·{@code hasSignupDraft} 는 가입 단계를 판정하기 위한
 * 값이다. 이 값들이 없으면, OAuth 콜백 쿼리로 한 번 받은 뒤 AT 쿠키만 들고 SPA 에 재진입한 사용자가 자신이 어느 단계인지 알 수 없어 이어서 작성할 수 없다.
 */
public record MyInfoResponse(
        Long memberId,
        String linearSolveHandle,
        MemberRole memberRole,
        AdminRole adminRole,
        boolean needEmailVerification,
        boolean isSignupCompleted,
        boolean hasSignupDraft,
        ApprovedNotificationDto approvedNotification) {

    /**
     * @param notificationTarget 승인 알림 표시 대상 행. 현재 학기가 아니라 모집 중 학기의 행일 수 있으며, 알림 판정에만 쓰인다 — 등급·역할은
     *     {@code member} 에서 온다.
     */
    public static MyInfoResponse of(Member member, SemesterMember notificationTarget, boolean hasSignupDraft) {

        boolean showApprovedNotification = notificationTarget != null
                && notificationTarget.getHasApprovedNotification() != null
                && notificationTarget.getHasApprovedNotification();

        return new MyInfoResponse(
                member.getId(),
                member.getLinearSolveHandle(),
                member.getMemberRole(),
                member.getAdminRole(),
                member.getEmailVerifiedAt() == null,
                Boolean.TRUE.equals(member.getIsSignupCompleted()),
                hasSignupDraft,
                showApprovedNotification ? ApprovedNotificationDto.from(notificationTarget.getSemester()) : null);
    }
}
