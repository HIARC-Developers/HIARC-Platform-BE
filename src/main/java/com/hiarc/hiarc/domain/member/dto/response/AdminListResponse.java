package com.hiarc.hiarc.domain.member.dto.response;

import com.hiarc.hiarc.domain.common.role.AdminRole;
import java.time.LocalDate;

public record AdminListResponse(
        Long memberId, String memberName, String linearSolveHandle, AdminRole adminRole, LocalDate adminStartedAt) {}
