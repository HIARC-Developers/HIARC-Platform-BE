package com.hiarc.hiarc.domain.member.dto.request;

import com.hiarc.hiarc.domain.common.role.AdminRole;
import jakarta.validation.constraints.NotBlank;

public record AdminCreateRequest(Long semesterId, @NotBlank String handle, AdminRole adminRole) {}
