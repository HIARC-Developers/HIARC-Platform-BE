package com.hiarc.hiarc.domain.recruitment.dto.request;

import jakarta.validation.constraints.NotNull;
import java.time.LocalDate;

public record RecruitmentCreateRequest(
        @NotNull LocalDate startDate, @NotNull LocalDate endDate) {}
