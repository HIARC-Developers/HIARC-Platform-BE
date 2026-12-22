package com.hiarc.hiarc.domain.semester.domain.event;

/**
 * {@link SemesterMemberStatusChangedEvent} 와 달리 현재 학기 가드 없이 발행. 리스너는 페이로드가 아닌 현재 DB 상태로 판정 필요.
 * 가드를 두지 않는 근거와 받는 쪽은 {@code SemesterMemberApprovalPublisher} 클래스 주석 참고
 */
public record SemesterMemberApprovedEvent(Long semesterMemberV3Id, Long memberV3Id) {}
