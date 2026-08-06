package com.hiarc.hiarc.domain.study.dto.request;

import jakarta.validation.constraints.NotNull;

// Todo: Url 형식 RegExp
public record CreateAssignmentRequest(
        @NotNull String requiredProblemUrl,
        @NotNull String practiceProblemUrl,
        @NotNull Integer minProblemCount) {}
