package com.hiarc.hiarc.domain.study.dto;

import java.util.Map;

public record StudyMemberDto(
        String memberName,
        String linearSolveHandle,
        String studentId,
        String phoneAddress,
        String email,
        String department,
        Map<Integer, Boolean> attendanceStatusByRound,
        int attendanceCount,
        Map<Integer, Boolean> assignmentStatusByRound,
        int assignmentCount) {} // 과제 통계
