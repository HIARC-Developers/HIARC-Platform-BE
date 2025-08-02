package com.hiarc.hiarc.domain.auth.dto.request;

import com.hiarc.hiarc.domain.member.domain.AbsenceStatus;
import com.hiarc.hiarc.domain.member.domain.Grade;

public record SignupRequest(
        String name,
        String phoneAddress,
        String studentId,
        String department,
        Boolean isDoubleMajor,
        Grade grade,
        AbsenceStatus absenceStatus,
        String bojHandle) {}
