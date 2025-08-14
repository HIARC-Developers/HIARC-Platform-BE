package com.hiarc.hiarc.domain.study.dto.response;

public record LectureSimpleResponse(
        Integer round,
        String title,
        Boolean isAttendanceCodeExist,
        Boolean isAttendanceCompleted,
        Boolean isAssignmentExist,
        Boolean isAssignmentCompleted) {}
