package com.hiarc.hiarc.domain.schedule.dto.request;

import jakarta.annotation.Nullable;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import java.time.LocalDate;

public record ScheduleRequestParam(
        @Nullable LocalDate median, @Min(3) @Max(7) Integer range) {}
