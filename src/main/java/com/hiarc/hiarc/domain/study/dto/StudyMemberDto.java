package com.hiarc.hiarc.domain.study.dto;

import java.util.List;

public record StudyMemberDto(
        String memberName,
        String bojHandle,
        String studentId,
        String phoneAddress,
        String email,
        String department,
        List<Boolean> attendances, // 회차별 출석 여부
        int attendanceCount, // 출석 통계
        List<Boolean> assignments, // 회차별 과제 완료 여부
        int assignmentCount) {} // 과제 통계
