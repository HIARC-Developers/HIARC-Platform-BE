package com.hiarc.hiarc.domain.recruitment.dto.request;

import java.time.LocalDateTime;

public record RecruitmentUpdateRequest(
        Long semesterId,
        LocalDateTime startDateTime,
        LocalDateTime endDateTime,
        String generalDescription,
        String militaryDescription,
        String greetingDescription) {}
