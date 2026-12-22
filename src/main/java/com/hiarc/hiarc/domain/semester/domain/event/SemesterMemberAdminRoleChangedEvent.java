package com.hiarc.hiarc.domain.semester.domain.event;

/** 회원 등급·직책은 member 모듈의 {@code SemesterEventHandler} 가 현재 DB 상태로 재계산하므로 페이로드는 ID 만 전달 */
public record SemesterMemberAdminRoleChangedEvent(Long semesterMemberV3Id, Long memberV3Id) {}
