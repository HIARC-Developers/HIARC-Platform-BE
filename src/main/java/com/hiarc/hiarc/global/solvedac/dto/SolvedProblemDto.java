package com.hiarc.hiarc.global.solvedac.dto;

import java.util.List;

public record SolvedProblemDto(Integer totalSolved, List<ProblemStatsDto> problemStats) {}
