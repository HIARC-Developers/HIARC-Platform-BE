package com.hiarc.hiarc.domain.study.dto.request;

public record CheckAttendanceRequest(Long memberId, Integer round, Boolean status) {}
