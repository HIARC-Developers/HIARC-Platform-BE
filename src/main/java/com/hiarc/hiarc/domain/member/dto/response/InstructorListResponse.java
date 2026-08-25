package com.hiarc.hiarc.domain.member.dto.response;

public record InstructorListResponse(
        Long memberId, String memberName, String linearSolveHandle, Long studyId, String studyName) {}
