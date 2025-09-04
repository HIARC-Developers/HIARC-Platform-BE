package com.hiarc.hiarc.global.boj.dto;

import com.fasterxml.jackson.annotation.JsonProperty;

public record BojAssignmentScoreboardDto(
        @JsonProperty("required") BojScoreboardResponseDto requiredScoreboard,
        @JsonProperty("practice") BojScoreboardResponseDto practiceScoreboard) {}
