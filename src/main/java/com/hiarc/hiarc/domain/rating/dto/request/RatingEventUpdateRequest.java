package com.hiarc.hiarc.domain.rating.dto.request;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import java.time.LocalDateTime;

public record RatingEventUpdateRequest(
        String description,
        @Min(2) @Max(5) Integer scoreMultiplier,
        LocalDateTime eventStartAt,
        LocalDateTime eventEndAt) {}
