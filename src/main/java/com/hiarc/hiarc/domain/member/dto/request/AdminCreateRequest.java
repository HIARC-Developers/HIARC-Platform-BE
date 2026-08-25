package com.hiarc.hiarc.domain.member.dto.request;

import com.hiarc.hiarc.domain.common.role.AdminRole;

public record AdminCreateRequest(Long semesterId, String linearSolveHandle, AdminRole adminRole) {}
