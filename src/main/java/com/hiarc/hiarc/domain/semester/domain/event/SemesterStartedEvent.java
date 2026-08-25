package com.hiarc.hiarc.domain.semester.domain.event;

/** 신학기가 시작(IN_PROGRESS)되었을 때 발행되는 도메인 이벤트 — 페이로드는 ID만. */
public record SemesterStartedEvent(Long semesterId) {}
