package com.hiarc.hiarc.domain.member.dto;

public record MemberExcelDto(
        // 기본 개인 정보
        String name,
        String linearSolveHandle,
        String studentId,
        String phoneAddress,
        String email,
        String department,
        String isDoubleMajor,
        String grade,
        String absenceStatus,
        // 명세에 따른 추가 정보
        String studiesInSemester, // 해당 학기의 참여/신청 스터디
        String previousSemesters, // 이전 참여 학기 목록
        String currentStatus // 현재 상태 (e.g., "학회원", "휴면")
        ) {}
