package com.hiarc.hiarc.global.crawling.dto;

import com.fasterxml.jackson.annotation.JsonProperty;

public record BojAssignmentScoreboardDto(
        @JsonProperty("required") BojScoreboardResponseDto requiredScoreboard,
        @JsonProperty("practice") BojScoreboardResponseDto practiceScoreboard) {}
