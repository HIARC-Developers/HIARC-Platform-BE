package com.hiarc.hiarc.domain.member.dto.request;

import com.hiarc.hiarc.domain.common.role.AdminRole;

public record AdminUpdateRequest(Long semesterId, AdminRole adminRole) {}
