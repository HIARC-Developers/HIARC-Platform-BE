package com.hiarc.hiarc.domain.semester.domain.event;

import com.hiarc.hiarc.domain.common.status.ApplicationStatus;

/** 학기 가입 신청 상태가 변경되었을 때 발행되는 도메인 이벤트 — 페이로드는 ID와 변경 상태만. */
public record SemesterMemberStatusChangedEvent(Long semesterMemberId, Long memberId, ApplicationStatus status) {}
