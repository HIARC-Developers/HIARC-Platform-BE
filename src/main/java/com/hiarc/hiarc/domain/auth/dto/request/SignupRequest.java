package com.hiarc.hiarc.domain.auth.dto.request;

import com.hiarc.hiarc.domain.member.domain.AbsenceStatus;
import com.hiarc.hiarc.domain.member.domain.Grade;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;

public record SignupRequest(
        @NotBlank(message = "이름은 필수 항목입니다.") String name,
        @NotBlank(message = "전화번호는 필수 항목입니다.")
                @Pattern(regexp = "^010-\\d{4}-\\d{4}$", message = "전화번호 형식이 올바르지 않습니다. (010-XXXX-XXXX)")
                String phoneAddress,
        @NotBlank(message = "학번은 필수 항목입니다.") @Pattern(regexp = "^[A-Za-z]\\d{6}$", message = "학번 형식이 올바르지 않습니다.")
                String studentId,
        @NotBlank(message = "학과는 필수 항목입니다.") String department,
        @NotNull(message = "복수전공 여부는 필수 항목입니다.") Boolean isDoubleMajor,
        @NotNull(message = "학년은 필수 항목입니다.") Grade grade,
        @NotNull(message = "재학 상태는 필수 항목입니다.") AbsenceStatus absenceStatus,
        @NotBlank(message = "백준 핸들은 필수 항목입니다.") String bojHandle) {}
