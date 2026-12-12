package com.hiarc.hiarc.domain.semester.domain.event;

import com.hiarc.hiarc.domain.common.status.ApplicationStatus;

/**
 * 학기 가입 신청 상태가 변경되었을 때 발행되는 도메인 이벤트 — 페이로드는 ID와 변경 상태만.
 *
 * <p>두 번호는 #196 부터 {@code semester_member_v3}·{@code member_v3} 의 번호다.
 */
public record SemesterMemberStatusChangedEvent(Long semesterMemberV3Id, Long memberV3Id, ApplicationStatus status) {}
