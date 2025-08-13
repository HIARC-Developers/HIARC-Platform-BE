package com.hiarc.hiarc.domain.study.dto.response;

public record CurrentStudyForAttendanceResponse(
        Long studyId, String studyName, Integer currentRound, String instructorName) {}
