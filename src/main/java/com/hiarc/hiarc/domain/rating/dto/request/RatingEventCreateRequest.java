package com.hiarc.hiarc.domain.rating.dto.request;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import java.time.LocalDateTime;

public record RatingEventCreateRequest(
        @NotNull Long seasonId,
        @NotBlank String description,
        @NotNull @Min(2) @Max(5) Integer scoreMultiplier,
        @NotNull LocalDateTime eventStartAt,
        @NotNull LocalDateTime eventEndAt) {}
