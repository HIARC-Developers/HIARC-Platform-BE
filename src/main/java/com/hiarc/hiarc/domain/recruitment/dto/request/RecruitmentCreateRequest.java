package com.hiarc.hiarc.domain.recruitment.dto.request;

import java.time.LocalDateTime;

public record RecruitmentCreateRequest(Long semesterId, LocalDateTime startDateTime, LocalDateTime endDateTime) {}
