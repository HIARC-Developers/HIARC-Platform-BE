package com.hiarc.hiarc.domain.award.dto.request;

import com.hiarc.hiarc.domain.award.dto.WinnerDto;
import java.time.LocalDate;
import java.util.List;

public record AdminAwardCreateRequest(
        String organization, String awardName, LocalDate awardDate, List<WinnerDto> winners) {}
