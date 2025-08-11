package com.hiarc.hiarc.domain.member.dto.response;

public record InstructorListResponse(
        Long memberId, String memberName, String bojHandle, Long studyId, String studyName) {}
