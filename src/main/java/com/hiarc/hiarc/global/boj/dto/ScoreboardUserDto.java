package com.hiarc.hiarc.global.boj.dto;

import com.fasterxml.jackson.annotation.JsonProperty;
import java.util.List;

public record ScoreboardUserDto(
        @JsonProperty("solved_problems") List<Integer> solvedProblems,
        @JsonProperty("solved_count") int solvedCount) {}
