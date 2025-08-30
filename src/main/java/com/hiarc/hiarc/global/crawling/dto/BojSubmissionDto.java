package com.hiarc.hiarc.global.crawling.dto;

import java.time.LocalDateTime;

public record BojSubmissionDto(String bojHandle, Integer problemId, LocalDateTime timestamp) {}
