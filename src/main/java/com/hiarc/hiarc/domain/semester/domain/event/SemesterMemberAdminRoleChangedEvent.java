package com.hiarc.hiarc.domain.semester.domain.event;

/**
 * SemesterMemberV3의 운영진 직책(AdminRole)이 변경되었다.
 *
 * <p>회원 등급·직책 반영은 member 모듈의 {@code SemesterEventHandler}가 {@code MemberRolePolicy}로 파생한다. 페이로드는 ID만 담는다 —
 * 핸들러는 스냅샷이 아닌 현재 DB 상태로부터 재계산하므로 멱등하다.
 *
 * <p>두 번호는 #196 부터 {@code semester_member_v3}·{@code member_v3} 의 번호다.
 */
public record SemesterMemberAdminRoleChangedEvent(Long semesterMemberV3Id, Long memberV3Id) {}
