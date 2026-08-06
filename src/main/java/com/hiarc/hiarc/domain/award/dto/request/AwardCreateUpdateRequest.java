package com.hiarc.hiarc.domain.award.dto.request;

import jakarta.validation.constraints.NotNull;
import java.time.LocalDate;

public record AwardCreateUpdateRequest(
        @NotNull String organization,
        @NotNull String awardName,
        String awardDetail,
        @NotNull LocalDate awardDate) {}
