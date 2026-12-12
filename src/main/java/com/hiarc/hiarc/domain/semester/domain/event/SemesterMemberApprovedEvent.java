package com.hiarc.hiarc.domain.semester.domain.event;

/**
 * 학회원 자격이 <b>승인</b>되었을 때 발행되는 도메인 이벤트 — 페이로드는 ID만.
 *
 * <p>{@link SemesterMemberStatusChangedEvent} 와 달리 <b>현재 학기 가드가 없다.</b> 근거와 지금의 소비자 현황은
 * {@code SemesterMemberApprovalPublisher} 의 클래스 주석에 있다.
 *
 * <p>리스너는 페이로드의 스냅샷이 아니라 항상 DB 를 다시 읽는다(멱등 규칙 1). 두 번호는 #196 부터 {@code
 * semester_member_v3}·{@code member_v3} 의 번호다.
 */
public record SemesterMemberApprovedEvent(Long semesterMemberV3Id, Long memberV3Id) {}
