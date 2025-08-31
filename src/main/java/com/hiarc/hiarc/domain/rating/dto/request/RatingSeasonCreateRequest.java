package com.hiarc.hiarc.domain.rating.dto.request;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import java.time.LocalDateTime;

public record RatingSeasonCreateRequest(
        @NotNull Long semesterId,
        @NotBlank String description,
        @NotNull LocalDateTime seasonStartAt,
        @NotNull LocalDateTime seasonEndAt) {}
