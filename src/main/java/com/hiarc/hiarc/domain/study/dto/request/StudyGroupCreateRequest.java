package com.hiarc.hiarc.domain.study.dto.request;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import java.util.List;

public record StudyGroupCreateRequest(
        @NotBlank String groupName, @NotEmpty List<String> linearSolveHandles) {}
