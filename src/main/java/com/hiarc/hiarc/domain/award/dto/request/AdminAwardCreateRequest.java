package com.hiarc.hiarc.domain.award.dto.request;

import com.hiarc.hiarc.domain.award.dto.WinnerDto;
import jakarta.validation.constraints.NotNull;
import java.time.LocalDate;
import java.util.List;

public record AdminAwardCreateRequest(
        @NotNull String organization,
        @NotNull String awardName,
        @NotNull LocalDate awardDate,
        List<WinnerDto> winners) {}
