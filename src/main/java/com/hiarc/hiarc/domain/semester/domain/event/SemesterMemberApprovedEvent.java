package com.hiarc.hiarc.domain.semester.domain.event;

/**
 * 학회원 자격이 <b>승인</b>되었을 때 발행되는 도메인 이벤트 — 페이로드는 ID만.
 *
 * <p>{@link SemesterMemberStatusChangedEvent} 와 달리 <b>현재 학기 가드가 없다.</b> 등급 파생과 달리 LinearSolve 팀 소속은
 * 학기와 무관하기 때문이다. 근거는 {@code SemesterMemberApprovalPublisher} 의 클래스 주석에 있다.
 *
 * <p>리스너는 페이로드의 스냅샷이 아니라 항상 DB 를 다시 읽는다(멱등 규칙 1).
 */
public record SemesterMemberApprovedEvent(Long semesterMemberId, Long memberId) {}
