package com.hiarc.hiarc.domain.award.dto.request;

import jakarta.validation.constraints.NotNull;
import java.time.LocalDate;

public record PersonalAwardCreateRequest(
        @NotNull String organization, @NotNull String awardName, String rank, @NotNull LocalDate awardDate) {}
