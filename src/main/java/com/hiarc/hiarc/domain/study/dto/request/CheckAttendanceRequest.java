package com.hiarc.hiarc.domain.study.dto.request;

public record CheckAttendanceRequest(Long memberId, Integer week, Boolean status) {}
