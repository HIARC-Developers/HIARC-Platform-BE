package com.hiarc.hiarc.domain.semester.domain.event;

import com.hiarc.hiarc.domain.common.status.ApplicationStatus;

public record SemesterMemberStatusChangedEvent(Long semesterMemberV3Id, Long memberV3Id, ApplicationStatus status) {}
