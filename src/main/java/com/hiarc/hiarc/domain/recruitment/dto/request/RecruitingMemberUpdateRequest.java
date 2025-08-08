package com.hiarc.hiarc.domain.recruitment.dto.request;

import com.hiarc.hiarc.domain.common.status.ApplicationStatus;
import jakarta.validation.constraints.NotNull;

public record RecruitingMemberUpdateRequest(@NotNull ApplicationStatus applicationStatus) {}
