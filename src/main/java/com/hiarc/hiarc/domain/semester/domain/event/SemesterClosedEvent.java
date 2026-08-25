package com.hiarc.hiarc.domain.semester.domain.event;

/** 학기가 종료(CLOSED)되었을 때 발행되는 도메인 이벤트 — 페이로드는 ID만. */
public record SemesterClosedEvent(Long semesterId) {}
