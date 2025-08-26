package com.hiarc.hiarc.domain.study.dto.response;

public record LectureSimpleResponse(
        Long announcementId,
        Integer round,
        String title,
        String place,
        Boolean isAttendanceCodeExist,
        Boolean isAttendanceCompleted,
        Boolean isAssignmentExist,
        Boolean isAssignmentCompleted) {}
