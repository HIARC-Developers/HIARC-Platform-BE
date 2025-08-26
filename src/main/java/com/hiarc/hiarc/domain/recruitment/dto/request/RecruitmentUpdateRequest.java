package com.hiarc.hiarc.domain.recruitment.dto.request;

import java.time.LocalDate;

public record RecruitmentUpdateRequest(
        LocalDate startDate,
        LocalDate endDate,
        String generalDescription,
        String militaryDescription,
        String greetingDescription) {}
