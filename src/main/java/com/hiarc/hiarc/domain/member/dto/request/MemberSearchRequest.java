package com.hiarc.hiarc.domain.member.dto.request;

import com.hiarc.hiarc.domain.common.role.MemberRole;

public record MemberSearchRequest(String name, String linearSolveHandle, Long semesterId, MemberRole memberRole) {}
