package com.hiarc.hiarc.domain.member.dto;

public record MemberExcelDto(
        String name,
        String handle,
        String studentId,
        String phoneAddress,
        String email,
        String department,
        String isDoubleMajor,
        String grade,
        String absenceStatus,
        String studiesInSemester, // 해당 학기의 참여/신청 스터디
        String previousSemesters, // 이전 참여 학기 목록
        String currentStatus // 예: "학회원", "휴면"
        ) {}
