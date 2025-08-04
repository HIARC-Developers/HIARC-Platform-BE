package com.hiarc.hiarc.domain.award.dto.request;

import com.hiarc.hiarc.domain.award.dto.WinnersDto;
import java.time.LocalDate;
import java.util.List;

public record OfficialAwardCreateRequest(
        String organization, String awardName, LocalDate awardDate, List<WinnersDto> winners) {}
