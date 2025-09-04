package com.hiarc.hiarc.domain.rating.dto;

import com.hiarc.hiarc.domain.rating.domain.Tier;

public record SolvedCountDto(Tier tier, Integer solvedCount) {}
