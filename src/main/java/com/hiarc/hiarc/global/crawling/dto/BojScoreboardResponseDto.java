package com.hiarc.hiarc.global.crawling.dto;

import com.fasterxml.jackson.annotation.JsonProperty;
import java.util.List;
import java.util.Map;

public record BojScoreboardResponseDto(
        @JsonProperty("total_problems") int totalProblems,
        @JsonProperty("problems") List<Integer> problems,
        @JsonProperty("users") Map<String, ScoreboardUserDto> users) {}
