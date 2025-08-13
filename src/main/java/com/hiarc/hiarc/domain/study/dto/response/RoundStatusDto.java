package com.hiarc.hiarc.domain.study.dto.response;

public record RoundStatusDto(Integer round, Boolean attendanceCompleted, Boolean assignmentCompleted) {
    public static RoundStatusDto of(Integer round, Boolean attendanceCompleted, Boolean assignmentCompleted) {
        return new RoundStatusDto(round, attendanceCompleted, assignmentCompleted);
    }
}
