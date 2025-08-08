package com.hiarc.hiarc.domain.auth.dto.request;

import com.hiarc.hiarc.domain.member.domain.AbsenceStatus;
import com.hiarc.hiarc.domain.member.domain.Grade;
import jakarta.validation.constraints.NotNull;

public record SignupRequest(
        @NotNull String name,
        @NotNull String phoneAddress,
        @NotNull String studentId,
        @NotNull String department,
        @NotNull Boolean isDoubleMajor,
        @NotNull Grade grade,
        @NotNull AbsenceStatus absenceStatus,
        @NotNull String bojHandle) {}
