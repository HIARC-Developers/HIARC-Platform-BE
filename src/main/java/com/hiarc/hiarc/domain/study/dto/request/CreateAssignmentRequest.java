package com.hiarc.hiarc.domain.study.dto.request;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

/** 링크는 형식을 검증하지 않고 받은 그대로 저장. 빈 링크만 {@code @NotBlank} 로 차단 */
public record CreateAssignmentRequest(
        @NotBlank String requiredProblemUrl,
        @NotBlank String practiceProblemUrl,
        @NotNull Integer minProblemCount) {}
