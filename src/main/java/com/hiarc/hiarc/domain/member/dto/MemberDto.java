package com.hiarc.hiarc.domain.member.dto;

public record MemberDto(
        String name,
        String linearSolveHandle,
        String studentId,
        String phoneAddress,
        String email,
        String department) {}
